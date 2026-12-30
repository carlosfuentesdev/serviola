package io.github.carlosfuentesdev.serviola.historico;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Medidas;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Probabilidad;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamanos;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reconstruye con fotos antiguas del catálogo qué se habría dicho de cada cruce uno y tres días antes, y en qué quedó.
 *
 * <p>El error de los datos se mide solo con las fotos del primer tramo de fechas, el de entrenamiento.
 */
public final class Historico {

  private static final double PARTE_DE_ENTRENAMIENTO = 0.7;
  private static final int[] ANTELACIONES_DIAS = {1, 3};
  private static final Duration DIA = Duration.ofDays(1);
  private static final Duration ALREDEDOR = Duration.ofMinutes(10);

  /** Para seguir a una pareja aunque acabe lejos. */
  private static final Cribador.Ajustes LEJOS = new Cribador.Ajustes(60, 200, 50, 400);

  /** Lo que se examina: si acaban a menos de esto. */
  private static final double CERCA_KM = 1;

  private Historico() {}

  /** Argumentos: carpeta de fotos, catálogo, tamaños de GCAT y carpeta de salida. */
  public static void main(String[] args) throws IOException {
    List<Foto> fotos;
    try (var ficheros = Files.list(Path.of(args[0]))) {
      fotos = ficheros.map(Historico::leer).sorted(Comparator.comparing(Foto::momento)).toList();
    }
    Satcat satcat;
    try (var texto = Csv.fichero(Path.of(args[1]))) {
      satcat = Satcat.leer(texto);
    }
    Tamanos tamanos;
    try (var texto = Csv.fichero(Path.of(args[2]))) {
      tamanos = new Tamanos(satcat, Medidas.leer(texto));
    }
    var salida = Files.createDirectories(Path.of(args[3]));
    int corte = (int) (fotos.size() * PARTE_DE_ENTRENAMIENTO);
    var starlink = ErrorMedido.medir(fotos.subList(0, corte), true);
    var resto = ErrorMedido.medir(fotos.subList(0, corte), false);
    Files.writeString(
        salida.resolve("error.csv"),
        "grupo,dias,casos,altura,avance,lado,altura_p95,avance_p95,lado_p95\n"
            + ErrorMedido.enCsv("STARLINK", starlink)
            + ErrorMedido.enCsv("RESTO", resto));

    var filas = new ArrayList<String>();
    filas.add(
        "foto,entrenamiento,antelacion,dias,principal,otro,starlink,distancia,altura,lado,cxx,cxy,cyy,velocidad,edad,edad_otro,"
            + "radio,probabilidad,peor_caso,fisico,final,final_altura,dias_final,datos_nuevos");
    var vigilados = satcat.activosDe("SPN");
    for (int i = 0; i < fotos.size(); i++) {
      var foto = fotos.get(i);
      for (int antelacion : ANTELACIONES_DIAS) {
        var inicio = foto.momento().plus(DIA.multipliedBy(antelacion));
        if (inicio.plus(DIA).isAfter(fotos.getLast().momento())) {
          continue;
        }
        for (var cruce : new Cribador(Cribador.Ajustes.HABITUALES).cribar(vigilados, foto.objetos(), inicio, DIA).acercamientos()) {
          var ultima = ultimaAntesDe(fotos, cruce.tca());
          var a = foto.objetos().get(cruce.principal());
          var b = foto.objetos().get(cruce.otro());
          var a2 = ultima.objetos().get(cruce.principal());
          var b2 = ultima.objetos().get(cruce.otro());
          if (a2 == null || b2 == null) {
            continue;
          }
          var tablaA = ErrorMedido.esStarlink(a) ? starlink : resto;
          var tablaB = ErrorMedido.esStarlink(b) ? starlink : resto;
          double edadA = a.antiguedadDias(cruce.tca());
          double edadB = b.antiguedadDias(cruce.tca());
          var v =
              ReglaPorUmbrales.valorar(
                  cruce, tablaA.a(edadA), tablaB.a(edadB),
                  tamanos.de(cruce.principal()).radioM() + tamanos.de(cruce.otro()).radioM());
          if (v.probabilidad() == null) {
            continue;
          }
          var fin = alFinal(a2, b2, cruce);
          var p = v.plano();
          filas.add(
              String.format(
                  Locale.ROOT,
                  "%s,%b,%d,%.3f,%d,%d,%b,%.4f,%.4f,%.4f,%.6f,%.6f,%.6f,%.3f,%.3f,%.3f,%.3f,%.4e,%.4e,%.4e,%.4f,%.4f,%.3f,%b",
                  foto.momento(), i < corte, antelacion, dias(foto.momento(), cruce.tca()), cruce.principal(), cruce.otro(), ErrorMedido.esStarlink(b),
                  cruce.distanciaKm(), p.y(), p.x(), p.cxx(), p.cxy(), p.cyy(), cruce.velocidadKms(), edadA, edadB,
                  v.radioM(), v.probabilidad(), v.peorCaso(), Probabilidad.deAcabarAMenosDe(p.ejesPrincipales(), CERCA_KM),
                  fin == null ? LEJOS.umbralKm() : fin.distanciaKm(), fin == null ? Double.NaN : fin.radialKm(),
                  dias(ultima.momento(), cruce.tca()), a2.epoca().isAfter(a.epoca()) && b2.epoca().isAfter(b.epoca())));
        }
      }
      if (i % 10 == 0) {
        System.out.printf("%s: %d filas%n", foto.momento(), filas.size() - 1);
      }
    }
    Files.write(salida.resolve("cruces.csv"), filas);
    System.out.printf("%d fotos y %d filas%n", fotos.size(), filas.size() - 1);
  }

  private static Foto leer(Path fichero) {
    try {
      return Foto.leer(fichero);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static Foto ultimaAntesDe(List<Foto> fotos, Instant tca) {
    return fotos.stream().filter(f -> !f.momento().isAfter(tca)).reduce((a, b) -> b).orElseThrow();
  }

  /** El mismo cruce con los datos de la última foto. Nulo si ya no pasan ni a 200 km. */
  static Acercamiento alFinal(Elementos a, Elementos b, Acercamiento cruce) {
    return new Cribador(LEJOS)
        .cribar(List.of(a.norad()), Map.of(a.norad(), a, b.norad(), b), cruce.tca().minus(ALREDEDOR), ALREDEDOR.multipliedBy(2)).acercamientos().stream()
            .min(Comparator.comparing(c -> Duration.between(c.tca(), cruce.tca()).abs()))
            .orElse(null);
  }

  private static double dias(Instant desde, Instant hasta) {
    return Duration.between(desde, hasta).toMillis() / 86400e3;
  }
}
