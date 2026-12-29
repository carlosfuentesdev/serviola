package io.github.carlosfuentesdev.serviola.nucleo.maniobra;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Instant;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.orbits.CartesianOrbit;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLEConstants;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.analytical.tle.generation.FixedPointTleGenerationAlgorithm;
import org.orekit.utils.PVCoordinates;

/**
 * Un acelerón o un frenazo instantáneo en la dirección del movimiento, el tipo de maniobra más habitual para evitar un choque.
 *
 * @param metrosPorSegundo positivo si acelera, negativo si frena
 */
public record Impulso(Instant momento, double metrosPorSegundo) {

  private static final double PRECISION = 1e-10;
  private static final int VUELTAS_MAXIMAS = 100;

  /**
   * Órbita que resulta de aplicarlo, descrita con los mismos elementos públicos que la original.
   *
   * <p>Así el resto del programa la trata como a un satélite más y se puede volver a cribar contra todo el catálogo.
   */
  public Elementos aplicar(Elementos original) {
    PVCoordinates antes = TLEPropagator.selectExtrapolator(original.tle(), Tiempo.TEME).getPVCoordinates(Tiempo.fecha(momento));
    Vector3D v = antes.getVelocity();
    return desdeEstado(new PVCoordinates(antes.getPosition(), v.add(metrosPorSegundo, v.normalize())), momento, original);
  }

  /** Los elementos públicos de quien está en ese sitio y con esa velocidad. Lo demás se copia de la plantilla. */
  static Elementos desdeEstado(PVCoordinates pv, Instant momento, Elementos plantilla) {
    var tle = plantilla.tle();
    var estado = new SpacecraftState(new CartesianOrbit(pv, Tiempo.TEME, Tiempo.fecha(momento), TLEConstants.MU));
    var nueva =
        new FixedPointTleGenerationAlgorithm(tle, PRECISION, VUELTAS_MAXIMAS, 1, Tiempo.UTC, Tiempo.TEME).generate(estado, tle);
    return new Elementos(
        plantilla.norad(),
        plantilla.nombre(),
        plantilla.internacional(),
        momento,
        nueva.getMeanMotion() * 43200 / Math.PI,
        nueva.getE(),
        Math.toDegrees(nueva.getI()),
        Math.toDegrees(nueva.getRaan()),
        Math.toDegrees(nueva.getPerigeeArgument()),
        Math.toDegrees(nueva.getMeanAnomaly()),
        plantilla.bstar(),
        plantilla.derivada1(),
        plantilla.derivada2(),
        plantilla.conjunto(),
        plantilla.vuelta());
  }
}
