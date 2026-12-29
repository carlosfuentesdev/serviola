package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;

/**
 * Radio de la esfera que encierra un objeto. Casi siempre es un supuesto: el catálogo no publica tamaños y la sección de radar falta en la
 * mayoría de los satélites.
 */
public final class Tamano {

  private static final double MINIMO_M = 0.1;

  private Tamano() {}

  /**
   * Radio en metros, tirando a grande.
   *
   * @param ficha nula si el objeto no está en el catálogo
   */
  public static double radioM(Satcat.Ficha ficha) {
    double supuesto = ficha == null ? 5 : porTipo(ficha.tipo());
    if (ficha == null || ficha.seccionRadar() == null) {
      return supuesto;
    }
    // Radio de un círculo con esa sección. Un satélite puede reflejar menos de lo que ocupa: no se baja de la mitad de lo supuesto.
    double radar = Math.sqrt(ficha.seccionRadar() / Math.PI);
    double suelo = ficha.tipo() == Satcat.Tipo.RESTO ? MINIMO_M : supuesto / 2;
    return Math.max(radar, suelo);
  }

  private static double porTipo(Satcat.Tipo tipo) {
    return switch (tipo) {
      case SATELITE, COHETE, DESCONOCIDO -> 5;
      case RESTO -> 1;
    };
  }
}
