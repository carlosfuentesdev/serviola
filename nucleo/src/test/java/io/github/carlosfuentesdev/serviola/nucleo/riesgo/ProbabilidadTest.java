package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.orekit.ssa.collision.shorttermencounter.probability.twod.Laas2015;
import org.orekit.ssa.collision.shorttermencounter.probability.twod.Patera2005;

class ProbabilidadTest {

  /** Integral por fuerza bruta de la campana sobre el círculo, sin usar Orekit. */
  private static double porCuadricula(PlanoDelCruce.Ejes e, double radioM) {
    int n = 2000;
    double paso = 2 * radioM / n;
    double sx = e.sigmaX() * 1000;
    double sy = e.sigmaY() * 1000;
    double suma = 0;
    for (int i = 0; i < n; i++) {
      double x = -radioM + (i + 0.5) * paso;
      for (int j = 0; j < n; j++) {
        double y = -radioM + (j + 0.5) * paso;
        if (x * x + y * y <= radioM * radioM) {
          double u = (x - e.x() * 1000) / sx;
          double v = (y - e.y() * 1000) / sy;
          suma += Math.exp(-(u * u + v * v) / 2);
        }
      }
    }
    return suma * paso * paso / (2 * Math.PI * sx * sy);
  }

  @ParameterizedTest
  @CsvSource({
    "0.05, 0.02, 0.1, 0.05, 10",
    "0.5, 0.1, 0.4, 0.06, 10",
    "2.0, 0.05, 1.5, 0.08, 6",
    "0.0, 0.0, 0.02, 0.02, 15",
    "1.0, 0.3, 5.0, 0.2, 10",
  })
  void coincideConLaIntegralYConOtrosDosMetodos(double x, double y, double sx, double sy, double radio) {
    var ejes = new PlanoDelCruce.Ejes(x, y, sx, sy);
    double p = Probabilidad.estimada(ejes, radio);
    assertThat(p).isCloseTo(porCuadricula(ejes, radio), within(p * 0.002));
    assertThat(Probabilidad.con(new Patera2005(), ejes, radio)).isCloseTo(p, within(p * 0.005));
    assertThat(Probabilidad.con(new Laas2015(), ejes, radio)).isCloseTo(p, within(p * 0.005));
  }

  @ParameterizedTest
  @CsvSource({
    "0.05, 0.02, 0.1, 0.05",
    "3.0, 0.4, 20, 0.3",
    "0.9, 0.3, 0.07, 0.07",
    "2.5, 1.2, 1.5, 0.5",
    "40, 0.1, 60, 0.4",
  })
  void acabarCercaCoincideConLaIntegral(double x, double y, double sx, double sy) {
    var ejes = new PlanoDelCruce.Ejes(x, y, sx, sy);
    assertThat(Probabilidad.deAcabarAMenosDe(ejes, 1)).isCloseTo(porCuadricula(ejes, 1000), within(1e-3));
  }

  @Test
  void elPeorCasoNoBajaDeNingunaEscalaPosible() {
    var ejes = new PlanoDelCruce.Ejes(1.2, 0.1, 3, 0.09);
    double peor = Probabilidad.peorCaso(ejes, 10);
    for (double raiz = 0.1; raiz <= 2; raiz += 0.05) {
      var otra = new PlanoDelCruce.Ejes(1.2, 0.1, 3 * raiz, 0.09 * raiz);
      assertThat(Probabilidad.estimada(otra, 10)).isLessThanOrEqualTo(peor * 1.001);
    }
  }

  @Test
  void conDatosPeoresLaProbabilidadBajaPeroElPeorCasoNo() {
    var buenos = new PlanoDelCruce.Ejes(0.2, 0.05, 0.2, 0.05);
    var malos = new PlanoDelCruce.Ejes(0.2, 0.05, 1.6, 0.4);
    assertThat(Probabilidad.estimada(malos, 10)).isLessThan(Probabilidad.estimada(buenos, 10) / 10);
    assertThat(Probabilidad.peorCaso(malos, 10)).isGreaterThan(Probabilidad.estimada(buenos, 10) * 0.99);
  }

  @Test
  void nuncaSaleDelCeroAlUno() {
    assertThat(Probabilidad.estimada(new PlanoDelCruce.Ejes(0, 0, 0.003, 0.003), 10)).isBetween(0.99, 1.0);
    assertThat(Probabilidad.estimada(new PlanoDelCruce.Ejes(4, 3, 0.05, 0.05), 10)).isBetween(0.0, 1e-300);
  }
}
