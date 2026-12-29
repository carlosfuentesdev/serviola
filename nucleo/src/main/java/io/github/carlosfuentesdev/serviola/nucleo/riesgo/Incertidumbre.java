package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

/**
 * Cuánto se equivocan los datos públicos según los días que pasan desde su época.
 *
 * <p>Sale de comparar una foto diaria del catálogo activo, de julio a noviembre de 2026: dónde decía la foto vieja que estaría cada objeto
 * y dónde lo situaba la nueva. Es el percentil 68 del error, y lo calcula el módulo {@code historico}. Hay dos grupos porque los Starlink
 * maniobran a menudo y sus datos envejecen mucho peor. Para restos y cohetes no hay medida propia: se usa la del resto.
 */
public enum Incertidumbre {
  STARLINK(
      new double[] {0.65, 1.02, 1.96, 2.99, 4.42, 6.59},
      new double[] {0.236, 0.297, 0.488, 0.895, 2.538, 9.411},
      new double[] {6.768, 14.507, 37.803, 76.401, 160.396, 339.032},
      new double[] {0.154, 0.221, 0.381, 0.564, 0.854, 1.301}),
  RESTO(
      new double[] {0.68, 1.01, 1.99, 3.00, 4.41, 6.57},
      new double[] {0.052, 0.084, 0.153, 0.229, 0.345, 0.519},
      new double[] {0.456, 0.687, 1.746, 3.601, 8.212, 18.967},
      new double[] {0.028, 0.049, 0.079, 0.114, 0.167, 0.247});

  /** Más allá de lo medido, el error crece más deprisa que el tiempo. Exponente supuesto. */
  private static final double CRECIMIENTO = 1.5;

  /** Error típico en kilómetros: en altura, a lo largo de la órbita y de lado. */
  public record Sigmas(double radialKm, double transversalKm, double normalKm) {}

  /** Edad típica, en días, de los datos de cada tramo en que se midió. */
  private final double[] dias;

  private final double[] radial;
  private final double[] transversal;
  private final double[] normal;

  Incertidumbre(double[] dias, double[] radial, double[] transversal, double[] normal) {
    this.dias = dias;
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

  private double interpolar(double[] valores, double d) {
    int ultimo = dias.length - 1;
    if (d <= dias[0]) {
      return valores[0];
    }
    if (d >= dias[ultimo]) {
      return valores[ultimo] * Math.pow(d / dias[ultimo], CRECIMIENTO);
    }
    int i = 1;
    while (dias[i] < d) {
      i++;
    }
    double f = (d - dias[i - 1]) / (dias[i] - dias[i - 1]);
    return valores[i - 1] + f * (valores[i] - valores[i - 1]);
  }
}
