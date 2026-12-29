package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

/**
 * Cuánto se equivocan los datos públicos según los días que pasan desde su época.
 *
 * <p><strong>Provisional.</strong> Sale de comparar seis fotos del catálogo activo, del 22 al 29 de diciembre de 2026: dónde decía la
 * foto vieja que estaría cada objeto y dónde lo situaba la nueva. Es el percentil 68 del error. Hay dos grupos porque los Starlink
 * maniobran a menudo y sus datos envejecen mucho peor. Para restos y cohetes no hay medida propia: se usa la del resto.
 */
public enum Incertidumbre {
  STARLINK(
      new double[] {0.148, 0.175, 0.294, 0.670, 1.109, 2.479},
      new double[] {5.671, 7.722, 17.369, 65.546, 98.364, 161.170},
      new double[] {0.140, 0.213, 0.379, 0.606, 0.880, 1.289}),
  RESTO(
      new double[] {0.047, 0.066, 0.129, 0.210, 0.319, 0.442},
      new double[] {0.398, 0.506, 1.348, 1.557, 6.688, 15.011},
      new double[] {0.029, 0.039, 0.076, 0.128, 0.209, 0.271});

  /** Centro, en días, de los tramos en que se midió. */
  private static final double[] DIAS = {0.55, 1.15, 2, 3, 4.5, 6.75};

  /** Más allá de lo medido, el error crece más deprisa que el tiempo. Exponente supuesto. */
  private static final double CRECIMIENTO = 1.5;

  /** Error típico en kilómetros: en altura, a lo largo de la órbita y de lado. */
  public record Sigmas(double radialKm, double transversalKm, double normalKm) {}

  private final double[] radial;
  private final double[] transversal;
  private final double[] normal;

  Incertidumbre(double[] radial, double[] transversal, double[] normal) {
    this.radial = radial;
    this.transversal = transversal;
    this.normal = normal;
  }

  public static Incertidumbre de(String nombre) {
    return nombre.startsWith("STARLINK") ? STARLINK : RESTO;
  }

  /** Error a unos días de la época de los datos, antes o después. */
  public Sigmas a(double dias) {
    double d = Math.abs(dias);
    return new Sigmas(interpolar(radial, d), interpolar(transversal, d), interpolar(normal, d));
  }

  private static double interpolar(double[] valores, double dias) {
    int ultimo = DIAS.length - 1;
    if (dias <= DIAS[0]) {
      return valores[0];
    }
    if (dias >= DIAS[ultimo]) {
      return valores[ultimo] * Math.pow(dias / DIAS[ultimo], CRECIMIENTO);
    }
    int i = 1;
    while (DIAS[i] < dias) {
      i++;
    }
    double f = (dias - DIAS[i - 1]) / (DIAS[i] - DIAS[i - 1]);
    return valores[i - 1] + f * (valores[i] - valores[i - 1]);
  }
}
