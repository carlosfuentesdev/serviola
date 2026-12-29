package io.github.carlosfuentesdev.serviola.nucleo.cribado;

import java.time.Instant;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.utils.PVCoordinates;

/**
 * Momento en que dos objetos pasan más cerca.
 *
 * @param principal satélite que se vigila
 * @param otro objeto con el que se cruza
 * @param tca instante de máxima cercanía
 * @param distanciaKm distancia en ese instante
 * @param velocidadKms velocidad relativa
 * @param radialKm separación en altura, vista desde el principal
 * @param transversalKm separación a lo largo de la órbita del principal
 * @param normalKm separación perpendicular a esa órbita
 * @param estadoPrincipal posición y velocidad en TEME, en metros
 * @param estadoOtro posición y velocidad en TEME, en metros
 */
public record Acercamiento(
    int principal,
    int otro,
    Instant tca,
    double distanciaKm,
    double velocidadKms,
    double radialKm,
    double transversalKm,
    double normalKm,
    PVCoordinates estadoPrincipal,
    PVCoordinates estadoOtro) {

  static Acercamiento de(int principal, int otro, Instant tca, PVCoordinates a, PVCoordinates b) {
    Vector3D separacion = b.getPosition().subtract(a.getPosition());
    Vector3D velocidad = b.getVelocity().subtract(a.getVelocity());
    Vector3D radial = a.getPosition().normalize();
    Vector3D normal = a.getMomentum().normalize();
    Vector3D transversal = normal.crossProduct(radial);
    return new Acercamiento(
        principal,
        otro,
        tca,
        separacion.getNorm() / 1000,
        velocidad.getNorm() / 1000,
        separacion.dotProduct(radial) / 1000,
        separacion.dotProduct(transversal) / 1000,
        separacion.dotProduct(normal) / 1000,
        a,
        b);
  }

  /** El mismo cruce, sea cual sea el orden de los dos objetos. */
  public boolean mismaPareja(int a, int b) {
    return (principal == a && otro == b) || (principal == b && otro == a);
  }
}
