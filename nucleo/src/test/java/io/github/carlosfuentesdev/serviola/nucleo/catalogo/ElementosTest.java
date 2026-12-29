package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;

class ElementosTest {

  /** Caso 00005 de la verificación pública de SGP4 (Vallado y otros, «Revisiting Spacetrack Report #3», 2006). */
  private static final String LINEA_1 = "1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753";

  private static final String LINEA_2 = "2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667";

  private static Elementos vanguard(int norad) {
    return new Elementos(
        norad, "VANGUARD 1", "1958-002B", Instant.parse("2000-06-27T18:50:19.733568Z"), 10.82419157, 0.1859667, 34.2682,
        348.7242, 331.7664, 19.3264, 0.28098e-4, 0.00000023, 0, 475, 41366);
  }

  @ParameterizedTest
  @CsvSource({
    "0,    7022.46529266, -1400.08296755,     0.03995155,  1.893841015,  6.405893759,  4.534807250",
    "360, -7154.03120202, -3783.17682504, -3536.19412294,  4.741887409, -4.151817765, -2.093935425",
    "720, -7134.59340119,  6531.68641334,  3260.27186483, -4.113793027, -2.911922039, -2.557327851"
  })
  void coincideConLaVerificacionPublicada(
      double minutos, double x, double y, double z, double vx, double vy, double vz) {
    var elementos = vanguard(5);
    var pv =
        TLEPropagator.selectExtrapolator(elementos.tle(), Tiempo.TEME)
            .getPVCoordinates(Tiempo.fecha(elementos.epoca()).shiftedBy(minutos * 60));

    assertThat(pv.getPosition().getX() / 1000).isCloseTo(x, within(1e-5));
    assertThat(pv.getPosition().getY() / 1000).isCloseTo(y, within(1e-5));
    assertThat(pv.getPosition().getZ() / 1000).isCloseTo(z, within(1e-5));
    assertThat(pv.getVelocity().getX() / 1000).isCloseTo(vx, within(1e-8));
    assertThat(pv.getVelocity().getY() / 1000).isCloseTo(vy, within(1e-8));
    assertThat(pv.getVelocity().getZ() / 1000).isCloseTo(vz, within(1e-8));
  }

  @Test
  void losCamposSueltosEquivalenALasDosLineas() {
    var deLineas = new TLE(LINEA_1, LINEA_2, Tiempo.UTC);
    var deCampos = vanguard(5).tle();

    assertThat(deCampos.getMeanMotion()).isCloseTo(deLineas.getMeanMotion(), within(1e-15));
    assertThat(deCampos.getMeanMotionFirstDerivative()).isCloseTo(deLineas.getMeanMotionFirstDerivative(), within(1e-25));
    assertThat(deCampos.getBStar()).isEqualTo(deLineas.getBStar());
    assertThat(deCampos.getDate().durationFrom(deLineas.getDate())).isCloseTo(0, within(1e-3));
    assertThat(deCampos.getLaunchYear()).isEqualTo(1958);
    assertThat(deCampos.getLaunchPiece()).isEqualTo("B");
  }

  @ParameterizedTest
  @ValueSource(ints = {99_999, 100_000, 101_844, 339_999, 340_000, 799_500_000})
  void elNumeroDeCatalogoNoCambiaLaOrbita(int norad) {
    var fecha = Tiempo.fecha(vanguard(5).epoca()).shiftedBy(3600);
    var esperado = TLEPropagator.selectExtrapolator(vanguard(5).tle(), Tiempo.TEME).getPVCoordinates(fecha);

    var tle = vanguard(norad).tle();

    assertThat(tle.getSatelliteNumber()).isEqualTo(norad);
    assertThat(TLEPropagator.selectExtrapolator(tle, Tiempo.TEME).getPVCoordinates(fecha).getPosition())
        .isEqualTo(esperado.getPosition());
  }

  @Test
  void loAltoYLoBajoDeLaOrbita() {
    // Apogeo y perigeo de Vanguard 1 en 2000: unos 3.840 y 650 km de altura.
    assertThat(vanguard(5).radioApogeoKm() - 6378.135).isBetween(3700.0, 4000.0);
    assertThat(vanguard(5).radioPerigeoKm() - 6378.135).isBetween(600.0, 700.0);
  }

  @Test
  void entreUtcYTaiHay37Segundos() {
    assertThat(Tiempo.UTC.offsetFromTAI(Tiempo.fecha(Instant.parse("2026-12-30T00:00:00Z"))).toDouble()).isEqualTo(-37);
  }
}
