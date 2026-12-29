package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import java.util.List;

/**
 * Qué se propone hacer con una alerta y por qué.
 *
 * @param probabilidad nula si el cruce es demasiado lento para el cálculo habitual
 * @param peorCaso nulo en el mismo caso
 */
public record Valoracion(
    Propuesta propuesta, List<Motivo> motivos, Double probabilidad, Double peorCaso, double radioM, PlanoDelCruce plano) {

  /** De más a menos urgente. */
  public enum Propuesta {
    MANIOBRA,
    VIGILAR,
    DESCARTAR
  }

  /** Razones, en el orden en que se cuentan. */
  public enum Motivo {
    /** La probabilidad llega al nivel en que muchas misiones maniobran. */
    PROBABILIDAD_ALTA,
    /** No llega a ese nivel, pero tampoco es despreciable. */
    PROBABILIDAD_MEDIA,
    /** La probabilidad es baja y lo seguiría siendo con otra incertidumbre. */
    PROBABILIDAD_BAJA,
    /** Con unos datos algo distintos, la probabilidad sí sería alta. */
    PEOR_CASO_ALTO,
    /** Los datos son tan imprecisos que la probabilidad baja no tranquiliza. */
    DATOS_IMPRECISOS,
    /** Pasan a distinta altura, con margen de sobra frente al error. */
    SEPARADOS_EN_ALTURA,
    /** Se cruzan tan despacio que el cálculo habitual no vale. */
    CRUCE_LENTO
  }
}
