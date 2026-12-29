package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Incertidumbre.Sigmas;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion.Motivo;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion.Propuesta;
import java.time.Instant;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.junit.jupiter.api.Test;
import org.orekit.utils.PVCoordinates;

class ReglaPorUmbralesTest {

  private static final Sigmas FINOS = new Sigmas(0.05, 0.4, 0.03);

  /** El principal va hacia +Y a 7.000 km del centro. El otro cruza hacia +Z, separado los kilómetros dados. */
  private static Acercamiento cruce(double alturaKm, double alLargoKm, Vector3D velocidadOtro) {
    var a = new PVCoordinates(new Vector3D(7_000_000, 0, 0), new Vector3D(0, 7_500, 0));
    var b = new PVCoordinates(new Vector3D(7_000_000 + alturaKm * 1000, alLargoKm * 1000, 0), velocidadOtro);
    double distancia = Math.hypot(alturaKm, alLargoKm);
    double velocidad = velocidadOtro.subtract(a.getVelocity()).getNorm() / 1000;
    return new Acercamiento(1, 2, Instant.EPOCH, distancia, velocidad, alturaKm, alLargoKm, 0, a, b);
  }

  private static final Vector3D HACIA_EL_NORTE = new Vector3D(0, 0, 7_500);

  @Test
  void elPlanoConservaLaDistanciaYLaAltura() {
    // Con velocidades iguales en Y y Z, el cruce viene a 45 grados: del kilómetro a lo largo se ve la parte perpendicular.
    var plano = PlanoDelCruce.de(cruce(0.3, 1, HACIA_EL_NORTE), FINOS, FINOS);
    assertThat(plano.y()).isCloseTo(0.3, within(1e-9));
    assertThat(Math.abs(plano.x())).isCloseTo(Math.sqrt(0.5), within(1e-9));
    assertThat(plano.cyy()).isCloseTo(2 * 0.05 * 0.05, within(1e-6));
    assertThat(plano.cxx()).isGreaterThan(plano.cyy());
  }

  @Test
  void unRoceConBuenosDatosPideManiobra() {
    var v = ReglaPorUmbrales.valorar(cruce(0.02, 0.1, HACIA_EL_NORTE), FINOS, FINOS, 10);
    assertThat(v.propuesta()).isEqualTo(Propuesta.MANIOBRA);
    assertThat(v.motivos()).startsWith(Motivo.PROBABILIDAD_ALTA);
    assertThat(v.probabilidad()).isGreaterThan(1e-4);
  }

  @Test
  void conAlturaDeSobraSeDescartaYSeDicePorQue() {
    var v = ReglaPorUmbrales.valorar(cruce(3, 0.1, HACIA_EL_NORTE), FINOS, FINOS, 10);
    assertThat(v.propuesta()).isEqualTo(Propuesta.DESCARTAR);
    assertThat(v.motivos()).containsExactly(Motivo.PROBABILIDAD_BAJA, Motivo.SEPARADOS_EN_ALTURA);
    assertThat(v.peorCaso()).isLessThan(1e-4);
  }

  @Test
  void conDatosMuyImprecisosNoSeDescartaUnCruceCercano() {
    var malos = new Sigmas(3, 160, 1.3);
    var v = ReglaPorUmbrales.valorar(cruce(0.02, 0.1, HACIA_EL_NORTE), malos, malos, 10);
    assertThat(v.probabilidad()).isLessThan(ReglaPorUmbrales.MEDIA);
    assertThat(v.peorCaso()).isLessThan(ReglaPorUmbrales.ALTA);
    assertThat(v.propuesta()).isEqualTo(Propuesta.VIGILAR);
    assertThat(v.motivos()).containsExactly(Motivo.PROBABILIDAD_BAJA, Motivo.DATOS_IMPRECISOS);
  }

  @Test
  void unCruceLentoNoLlevaProbabilidad() {
    var v = ReglaPorUmbrales.valorar(cruce(0.5, 1, new Vector3D(0, 7_500, 2)), FINOS, FINOS, 10);
    assertThat(v.propuesta()).isEqualTo(Propuesta.VIGILAR);
    assertThat(v.motivos()).containsExactly(Motivo.CRUCE_LENTO);
    assertThat(v.probabilidad()).isNull();
    assertThat(v.peorCaso()).isNull();
  }

  @Test
  void elErrorCreceConLosDias() {
    for (Incertidumbre grupo : Incertidumbre.values()) {
      double anterior = 0;
      for (double dias = 0; dias <= 14; dias += 0.25) {
        double ahora = grupo.a(dias).transversalKm();
        assertThat(ahora).isGreaterThanOrEqualTo(anterior);
        assertThat(grupo.a(-dias)).isEqualTo(grupo.a(dias));
        anterior = ahora;
      }
    }
    assertThat(Incertidumbre.de("STARLINK-5125")).isEqualTo(Incertidumbre.STARLINK);
    assertThat(Incertidumbre.de("LUR-1")).isEqualTo(Incertidumbre.RESTO);
    assertThat(Incertidumbre.RESTO.a(1.99).transversalKm()).isCloseTo(1.746, within(1e-12));
  }
}
