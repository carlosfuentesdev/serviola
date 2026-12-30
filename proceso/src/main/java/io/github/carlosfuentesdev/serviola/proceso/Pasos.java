package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.alerta.Enlazador;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.FormatoInesperado;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.maniobra.Planificador;
import io.github.carlosfuentesdev.serviola.nucleo.recorrido.Recorrido;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamanos;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Lo que hace cada paso de la pasada. Todos se pueden repetir sin estropear nada. */
@Component
class Pasos {

  private static final Logger LOG = LoggerFactory.getLogger(Pasos.class);
  private static final Duration VENTANA = Duration.ofDays(7);

  /** Cada una vuelve a cribar todo el catálogo. */
  private static final int MANIOBRAS_MAXIMAS = 3;

  /**
   * Una maniobra simulada.
   *
   * @param plan nulo si ninguna de las probadas sirve
   */
  record Maniobra(String alerta, Planificador.Plan plan) {}

  /** Lo que hace falta para dibujar un cruce en el globo: primero el satélite vigilado y después el otro. */
  record EnElGlobo(Instant tca, int pasoSegundos, List<String> nombres, List<int[]> km) {
    static EnElGlobo de(Acercamiento cruce, Elementos principal, Elementos otro) {
      return new EnElGlobo(
          cruce.tca(),
          Recorrido.PASO_SEGUNDOS,
          List.of(principal.nombre(), otro.nombre()),
          List.of(Recorrido.alrededor(principal, cruce.tca()), Recorrido.alrededor(otro, cruce.tca())));
    }
  }

  /** Cifras del cribado que se enseñan. */
  record Cribado(
      int objetos, int apartadas, int espanoles, int vigilados, int candidatos, long parejas, long posiciones, int incompletos,
      int acercamientos, double segundos) {}

  private final Ajustes ajustes;
  private final Almacen almacen;
  private final Descargador descargador;
  private final Gcat gcat;
  private final Bitacora bitacora;
  private final Historia historia;
  private final JsonMapper json;
  private final String codigo;

  Pasos(
      Ajustes ajustes,
      Almacen almacen,
      Descargador descargador,
      Gcat gcat,
      Bitacora bitacora,
      Historia historia,
      JsonMapper json,
      @Value("${GITHUB_SHA:local}") String codigo) {
    this.ajustes = ajustes;
    this.almacen = almacen;
    this.descargador = descargador;
    this.gcat = gcat;
    this.bitacora = bitacora;
    this.historia = historia;
    this.json = json;
    this.codigo = codigo;
  }

  void cargar(Instant pasada) throws IOException, SQLException {
    bitacora.cargar(historia);
    LOG.info("Historia: {}", historia.registro());
  }

  void descargar(Instant pasada) throws IOException, InterruptedException {
    almacen.olvidarAntesDe(pasada.minus(ajustes.guardarFotos()));
    for (Fuente fuente : Fuente.values()) {
      if (almacen.tiene(pasada, fuente)) {
        LOG.info("{} ya estaba descargado", fuente.nombre);
        continue;
      }
      try {
        almacen.guardar(pasada, fuente, descargador);
      } catch (IOException e) {
        if (fuente.obligatoria) {
          throw new FuenteSinRespuesta(fuente, e);
        }
        LOG.warn("Se sigue sin {}: {}", fuente.nombre, e.getMessage());
      }
    }
    gcat.actualizar(pasada);
  }

  void comprobar(Instant pasada) throws IOException {
    try {
      var problemas =
          Control.problemas(
              almacen.elementos(pasada), almacen.satcat(pasada), pasada, ajustes.minimoObjetos(), historia.objetosDeLaAnterior());
      if (!problemas.isEmpty()) {
        throw new DatosInvalidos(String.join(". ", problemas));
      }
    } catch (FormatoInesperado | IllegalArgumentException | UncheckedIOException e) {
      throw new DatosInvalidos(e);
    }
  }

  void cribar(Instant pasada) throws IOException {
    var lectura = almacen.elementos(pasada);
    var satcat = almacen.satcat(pasada);
    var catalogo = lectura.elementos();
    var tamanos = new Tamanos(satcat, gcat.medidas());
    var vigilados = satcat.activosDe("SPN");
    var r = new Cribador(Cribador.Ajustes.HABITUALES).cribar(vigilados, catalogo, pasada, VENTANA);
    var identificadores = Enlazador.enlazar(r.acercamientos(), historia.conocidas(pasada));
    var alertas =
        r.acercamientos().stream()
            .map(c -> Alerta.de(identificadores.get(c), c, catalogo.get(c.principal()), catalogo.get(c.otro()), tamanos))
            .toList();
    historia.guardarHoy(pasada, alertas);
    var cifras =
        new Cribado(
            catalogo.size(), lectura.rechazos().size(), vigilados.size(), r.vigilados(), r.candidatos(), r.parejas(), r.posiciones(),
            r.incompletos().size(), alertas.size(), r.tiempo().toMillis() / 1000.0);
    historia.guardarParte("cribado", json.writeValueAsString(cifras));
    LOG.info("{}", cifras);

    var planificador =
        new Planificador(catalogo, norad -> tamanos.de(norad).radioM(), pasada, pasada.plus(VENTANA));
    var maniobras =
        alertas.stream()
            .filter(a -> a.valoracion().propuesta() == Valoracion.Propuesta.MANIOBRA)
            .sorted(Comparator.comparingDouble((Alerta a) -> -a.valoracion().probabilidad()))
            .limit(MANIOBRAS_MAXIMAS)
            .map(a -> new Maniobra(a.id(), planificador.planear(a.cruce())))
            .toList();
    historia.guardarParte("maniobras", json.writeValueAsString(maniobras));
    LOG.info("{}", maniobras);

    var enElGlobo =
        alertas.stream()
            .filter(a -> vaAlGlobo(a.valoracion()))
            .collect(
                Collectors.toMap(
                    Alerta::id, a -> EnElGlobo.de(a.cruce(), catalogo.get(a.cruce().principal()), catalogo.get(a.cruce().otro()))));
    historia.guardarParte("globo", json.writeValueAsString(enElGlobo));
  }

  /** Las que la web pone en «Preparar una maniobra» o en «Vigilar». Es la misma regla que `grupoDe`, en `web/src/app/texto.ts`. */
  private static boolean vaAlGlobo(Valoracion v) {
    var motivos = v.motivos();
    return switch (v.propuesta()) {
      case MANIOBRA -> true;
      case DESCARTAR -> false;
      case VIGILAR ->
          !motivos.contains(Valoracion.Motivo.CRUCE_LENTO)
              && (!motivos.contains(Valoracion.Motivo.DATOS_IMPRECISOS)
                  || motivos.contains(Valoracion.Motivo.PROBABILIDAD_MEDIA)
                  || motivos.contains(Valoracion.Motivo.PEOR_CASO_ALTO));
    };
  }

  void examinar(Instant pasada) throws IOException {
    Examen examen = null;
    if (almacen.tiene(pasada, Fuente.SOCRATES)) {
      try {
        examen = Examen.hacer(almacen, pasada);
      } catch (FormatoInesperado | IllegalArgumentException | DateTimeException | UncheckedIOException e) {
        LOG.warn("No se entiende la lista de SOCRATES y se sigue sin comparar", e);
      }
    }
    historia.guardarParte("examen", json.writeValueAsString(examen));
    LOG.info("{}", examen);
  }

  void publicar(Instant pasada) throws IOException, SQLException {
    var satcat = almacen.satcat(pasada);
    var alertas = historia.vista(satcat, new Tamanos(satcat, gcat.medidas()));
    var propuestas = alertas.stream().collect(Collectors.groupingBy(Vista.Alerta::propuesta, Collectors.counting()));
    var resumen = new LinkedHashMap<String, Object>();
    resumen.put("pasada", pasada);
    resumen.put("metodo", ReglaPorUmbrales.VERSION);
    resumen.put("codigo", codigo);
    resumen.put("fuentes", Stream.concat(almacen.recibos(pasada).stream(), Stream.ofNullable(gcat.recibo())).toList());
    resumen.put("cribado", json.readTree(historia.parte("cribado")));
    resumen.put("examen", json.readTree(historia.parte("examen")));
    resumen.put("propuestas", propuestas);
    resumen.put("maniobras", json.readTree(historia.parte("maniobras")));
    bitacora.anotar(pasada, json.writeValueAsString(resumen), historia);

    resumen.put("registro", historia.registro());
    resumen.put("aciertos", historia.aciertos(Instant.now()));
    resumen.put("alertas", solo(alertas, a -> !a.propuesta().equals("DESCARTAR")));
    var web = Files.createDirectories(ajustes.datos().resolve("web"));
    json.writeValue(web.resolve("bandeja.json"), resumen);
    json.writeValue(web.resolve("descartadas.json"), solo(alertas, a -> a.propuesta().equals("DESCARTAR")));
    json.writeValue(web.resolve("globo.json"), json.readTree(historia.parte("globo")));
    LOG.info("Publicado: {}", propuestas);
  }

  private static List<Vista.Alerta> solo(List<Vista.Alerta> alertas, Predicate<Vista.Alerta> condicion) {
    return alertas.stream().filter(condicion).toList();
  }
}
