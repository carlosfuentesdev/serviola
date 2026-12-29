package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.utils.PVCoordinates;

/**
 * El cruce visto de frente, en el plano perpendicular a la velocidad relativa.
 *
 * <p>En un encuentro rápido solo importa ese plano: lo que falte o sobre en la dirección del movimiento cambia cuándo se cruzan, no lo
 * cerca que pasan. El principal está en el centro. El eje vertical es la altura; el horizontal, de lado.
 *
 * @param x separación horizontal, en kilómetros
 * @param y separación vertical, en kilómetros
 * @param cxx varianza horizontal, en km²
 * @param cxy covarianza, en km²
 * @param cyy varianza vertical, en km²
 * @param sigmaMaximaKm mayor error típico en cualquier dirección del espacio, no solo en el plano
 */
public record PlanoDelCruce(double x, double y, double cxx, double cxy, double cyy, double sigmaMaximaKm) {

  /** La misma situación girada para que los dos errores sean independientes. */
  public record Ejes(double x, double y, double sigmaX, double sigmaY) {
    /** Distancia al cuadrado medida en errores típicos. */
    public double mahalanobis2() {
      return x * x / (sigmaX * sigmaX) + y * y / (sigmaY * sigmaY);
    }
  }

  public static PlanoDelCruce de(Acercamiento cruce, Incertidumbre.Sigmas principal, Incertidumbre.Sigmas otro) {
    Vector3D separacion = cruce.estadoOtro().getPosition().subtract(cruce.estadoPrincipal().getPosition());
    Vector3D movimiento = cruce.estadoOtro().getVelocity().subtract(cruce.estadoPrincipal().getVelocity()).normalize();
    Vector3D arriba = cruce.estadoPrincipal().getPosition().normalize();
    Vector3D vertical = arriba.subtract(arriba.dotProduct(movimiento), movimiento).normalize();
    Vector3D horizontal = vertical.crossProduct(movimiento);

    var a = ejes(cruce.estadoPrincipal());
    var b = ejes(cruce.estadoOtro());
    double cxx = varianza(horizontal, horizontal, a, principal) + varianza(horizontal, horizontal, b, otro);
    double cxy = varianza(horizontal, vertical, a, principal) + varianza(horizontal, vertical, b, otro);
    double cyy = varianza(vertical, vertical, a, principal) + varianza(vertical, vertical, b, otro);
    double mayor =
        Math.hypot(
            Math.max(principal.radialKm(), Math.max(principal.transversalKm(), principal.normalKm())),
            Math.max(otro.radialKm(), Math.max(otro.transversalKm(), otro.normalKm())));
    return new PlanoDelCruce(
        separacion.dotProduct(horizontal) / 1000, separacion.dotProduct(vertical) / 1000, cxx, cxy, cyy, mayor);
  }

  public Ejes ejesPrincipales() {
    double giro = 0.5 * Math.atan2(2 * cxy, cxx - cyy);
    double c = Math.cos(giro);
    double s = Math.sin(giro);
    double vx = c * c * cxx + 2 * c * s * cxy + s * s * cyy;
    double vy = s * s * cxx - 2 * c * s * cxy + c * c * cyy;
    return new Ejes(c * x + s * y, -s * x + c * y, Math.sqrt(vx), Math.sqrt(vy));
  }

  /** Direcciones en altura, a lo largo de la órbita y de lado. */
  private static Vector3D[] ejes(PVCoordinates estado) {
    Vector3D radial = estado.getPosition().normalize();
    Vector3D normal = estado.getMomentum().normalize();
    return new Vector3D[] {radial, normal.crossProduct(radial), normal};
  }

  private static double varianza(Vector3D u, Vector3D v, Vector3D[] ejes, Incertidumbre.Sigmas s) {
    return u.dotProduct(ejes[0]) * v.dotProduct(ejes[0]) * s.radialKm() * s.radialKm()
        + u.dotProduct(ejes[1]) * v.dotProduct(ejes[1]) * s.transversalKm() * s.transversalKm()
        + u.dotProduct(ejes[2]) * v.dotProduct(ejes[2]) * s.normalKm() * s.normalKm();
  }
}
