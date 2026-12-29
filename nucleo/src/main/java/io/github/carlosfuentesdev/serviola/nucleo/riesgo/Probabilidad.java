package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import org.orekit.ssa.collision.shorttermencounter.probability.twod.Alfano2005;
import org.orekit.ssa.collision.shorttermencounter.probability.twod.ShortTermEncounter2DPOCMethod;

/** Probabilidad de choque en un encuentro rápido, con los métodos publicados que trae Orekit. */
public final class Probabilidad {

  /** Los datos podrían ser hasta diez veces más precisos de lo que creemos… */
  private static final double ESCALA_MINIMA = 0.01;

  /** …o hasta el doble de imprecisos. */
  private static final double ESCALA_MAXIMA = 4;

  private static final ShortTermEncounter2DPOCMethod HABITUAL = new Alfano2005();

  private Probabilidad() {}

  /** Probabilidad con la incertidumbre estimada. El radio es la suma de los dos objetos, en metros. */
  public static double estimada(PlanoDelCruce.Ejes ejes, double radioM) {
    return con(HABITUAL, ejes, radioM);
  }

  public static double con(ShortTermEncounter2DPOCMethod metodo, PlanoDelCruce.Ejes ejes, double radioM) {
    double p = metodo.compute(ejes.x() * 1000, ejes.y() * 1000, ejes.sigmaX() * 1000, ejes.sigmaY() * 1000, radioM).getValue();
    return Math.clamp(p, 0, 1);
  }

  /**
   * La mayor probabilidad posible si la incertidumbre estuviera mal estimada.
   *
   * <p>Con datos muy malos, la probabilidad baja porque el objeto podría estar en cualquier parte, no porque el cruce sea seguro. Se
   * busca la escala de la incertidumbre que da el valor más alto, dentro de unos límites razonables. Para objetos pequeños frente al error,
   * ese máximo está donde la varianza vale la mitad de la distancia al cuadrado.
   */
  public static double peorCaso(PlanoDelCruce.Ejes ejes, double radioM) {
    double escala = Math.clamp(ejes.mahalanobis2() / 2, ESCALA_MINIMA, ESCALA_MAXIMA);
    double raiz = Math.sqrt(escala);
    return estimada(new PlanoDelCruce.Ejes(ejes.x(), ejes.y(), ejes.sigmaX() * raiz, ejes.sigmaY() * raiz), radioM);
  }
}
