package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.FormatoInesperado;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.referencia.Contraste;
import io.github.carlosfuentesdev.serviola.nucleo.referencia.Socrates;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * El cribado propio frente a la última lista de SOCRATES.
 *
 * <p>SOCRATES publica su lista horas después de calcularla. Para comparar con los mismos datos se busca, entre los catálogos guardados de los últimos
 * días, el que más se parece al que usó, y se vuelve a cribar con él.
 *
 * @param desde primer cruce de la lista de SOCRATES
 * @param catalogo pasada de la que sale el catálogo usado
 * @param objetos los que aparecen en la lista de SOCRATES
 * @param objetosIguales aquellos de los que tenemos los mismos datos
 */
record Examen(Instant desde, Instant catalogo, int objetos, int objetosIguales, List<Tramo> tramos) {

  private static final Logger LOG = LoggerFactory.getLogger(Examen.class);
  private static final Duration VENTANA = Duration.ofDays(7);
  private static final Duration BORDE = Duration.ofMinutes(1);

  /** Comparación en las primeras horas de la ventana, con sus denominadores. */
  record Tramo(
      int horas,
      int deSocrates,
      int deSocratesComparables,
      int encontrados,
      int propios,
      int propiosComparables,
      int deMas,
      Double distanciaMedianaM,
      Double distanciaMaximaM) {

    static Tramo de(int horas, Contraste c) {
      return new Tramo(
          horas, c.deSocrates(), c.deSocratesComparables(), c.encontrados(), c.propios(), c.propiosComparables(), c.deMas().size(),
          siHay(c.distanciaMedianaM()), siHay(c.distanciaMaximaM()));
    }

    private static Double siHay(double valor) {
      return Double.isNaN(valor) ? null : Double.valueOf(valor);
    }
  }

  static Examen hacer(Almacen almacen, Instant pasada) throws IOException {
    var socrates = almacen.socrates(pasada);
    if (socrates.isEmpty()) {
      throw new FormatoInesperado("La lista de SOCRATES está vacía");
    }
    Instant mejor = pasada;
    Map<Integer, Elementos> catalogo = Map.of();
    int iguales = -1;
    for (Instant foto : almacen.fotos()) {
      var elementos = almacen.elementos(foto).elementos();
      int n = Contraste.conLosMismosDatos(socrates, elementos).size();
      if (n > iguales) {
        mejor = foto;
        catalogo = elementos;
        iguales = n;
      }
    }
    var vigilados = almacen.satcat(pasada).activosDe("SPN");
    Instant desde = socrates.stream().map(Socrates.Fila::tca).min(Instant::compareTo).orElseThrow().truncatedTo(ChronoUnit.SECONDS);
    // Un minuto más por cada lado: un cruce en el borde de la ventana no se puede detectar.
    var propios =
        new Cribador(Cribador.Ajustes.HABITUALES)
            .cribar(vigilados, catalogo, desde.minus(BORDE), VENTANA.plus(BORDE).plus(BORDE))
            .acercamientos();
    var elegido = catalogo;
    var tramos =
        Stream.of(24, 72, 168)
            .map(h -> Tramo.de(h, Contraste.entre(socrates, propios, elegido, vigilados, desde, desde.plus(h, ChronoUnit.HOURS))))
            .toList();
    // Cada diferencia puede ser un fallo del cribado: con esto se sabe por dónde empezar a mirar.
    var semana = Contraste.entre(socrates, propios, elegido, vigilados, desde, desde.plus(VENTANA));
    semana.escapados().forEach(f -> LOG.info("Falta {} con {}, {}, a {} km", f.a(), f.b(), f.tca(), f.distanciaKm()));
    semana.deMas().forEach(a -> LOG.info("Sobra {} con {}, {}, a {} km", a.principal(), a.otro(), a.tca(), a.distanciaKm()));
    int objetos = (int) socrates.stream().flatMap(f -> Stream.of(f.a(), f.b())).distinct().count();
    return new Examen(desde, mejor, objetos, iguales, tramos);
  }
}
