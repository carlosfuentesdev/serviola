package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

/**
 * Tamaño de un objeto y de dónde sale.
 *
 * @param radioM radio de la esfera que lo encierra, en metros
 */
public record Tamano(double radioM, Origen origen) {

  /** De más a menos fiable. */
  public enum Origen {
    /** Lo publica GCAT. */
    CATALOGO,
    /** Lo publica GCAT como estimación, o es el de los últimos de su misma serie. */
    ESTIMADO,
    /** Sale de su sección de radar. */
    RADAR,
    /** No hay dato: es el habitual de su tipo. */
    SUPUESTO
  }
}
