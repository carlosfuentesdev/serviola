package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Medidas;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamano.Origen;
import java.util.Comparator;

/** Decide el tamaño de cada objeto con el mejor dato que haya. La probabilidad de choque va con el cuadrado del radio, así que importa. */
public final class Tamanos {

  private static final String SERIE = "STARLINK";
  private static final double MINIMO_M = 0.05;

  private final Satcat satcat;
  private final Medidas medidas;

  /** El de los últimos Starlink medidos. GCAT tarda meses en recoger los nuevos, y son todos iguales. */
  private final Tamano ultimoDeLaSerie;

  public Tamanos(Satcat satcat, Medidas medidas) {
    this.satcat = satcat;
    this.medidas = medidas;
    this.ultimoDeLaSerie =
        satcat.numerosDe(SERIE).stream()
            .filter(n -> medidas.de(n) != null)
            .max(Comparator.naturalOrder())
            .map(n -> new Tamano(medidas.de(n).mayorM() / 2, Origen.ESTIMADO))
            .orElse(null);
  }

  public Tamano de(int norad) {
    var medida = medidas.de(norad);
    if (medida != null) {
      return new Tamano(Math.max(medida.mayorM() / 2, MINIMO_M), medida.estimada() ? Origen.ESTIMADO : Origen.CATALOGO);
    }
    var ficha = satcat.ficha(norad);
    if (ficha == null) {
      return new Tamano(habitual(Satcat.Tipo.DESCONOCIDO), Origen.SUPUESTO);
    }
    if (ultimoDeLaSerie != null && ficha.nombre().startsWith(SERIE)) {
      return ultimoDeLaSerie;
    }
    double habitual = habitual(ficha.tipo());
    if (ficha.seccionRadar() == null) {
      return new Tamano(habitual, Origen.SUPUESTO);
    }
    // Radio de un círculo con esa sección. Un satélite puede reflejar menos de lo que ocupa: no se baja de la mitad de lo habitual.
    double suelo = ficha.tipo() == Satcat.Tipo.RESTO ? MINIMO_M : habitual / 2;
    return new Tamano(Math.max(Math.sqrt(ficha.seccionRadar() / Math.PI), suelo), Origen.RADAR);
  }

  /**
   * Valores centrales de lo que hay en órbita, medidos el 30/12/2026. En GCAT, la mitad de los satélites que no son Starlink tiene menos de 2,5 m
   * de radio, y la mitad de los cohetes, menos de 2,1. Los restos tienen una mediana de 0,07 m por radar, que ve menos de lo que ocupan: se toma el doble.
   */
  private static double habitual(Satcat.Tipo tipo) {
    return switch (tipo) {
      case SATELITE, DESCONOCIDO -> 2.5;
      case COHETE -> 2.1;
      case RESTO -> 0.15;
    };
  }
}
