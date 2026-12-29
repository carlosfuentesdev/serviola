package io.github.carlosfuentesdev.serviola.nucleo.cribado;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.errors.OrekitException;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.PVCoordinates;

/**
 * Trayectoria de un objeto con SGP4, en segundos desde el principio de la ventana.
 *
 * <p>El propagador de Orekit guarda estado entre llamadas: cada hilo necesita el suyo.
 */
final class Trayectoria {

  private static final double RADIO_MINIMO_M = 6_400_000;

  private final TLEPropagator propagador;
  private final AbsoluteDate inicio;

  Trayectoria(Elementos elementos, AbsoluteDate inicio) {
    this.propagador = TLEPropagator.selectExtrapolator(elementos.tle(), Tiempo.TEME);
    this.inicio = inicio;
  }

  PVCoordinates en(double segundos) {
    return propagador.getPVCoordinates(inicio.shiftedBy(segundos));
  }

  /**
   * Rellena {@code destino} con posición (m) y velocidad (m/s) en cada fecha.
   *
   * @return cuántas fechas se han podido calcular; menos que las pedidas si el objeto cae antes
   */
  int muestrear(AbsoluteDate[] fechas, double[] destino) {
    for (int k = 0; k < fechas.length; k++) {
      PVCoordinates pv;
      try {
        pv = propagador.getPVCoordinates(fechas[k]);
      } catch (OrekitException e) {
        return k;
      }
      Vector3D p = pv.getPosition();
      Vector3D v = pv.getVelocity();
      if (!(p.getNorm2Sq() > RADIO_MINIMO_M * RADIO_MINIMO_M)) {
        return k;
      }
      int i = 6 * k;
      destino[i] = p.getX();
      destino[i + 1] = p.getY();
      destino[i + 2] = p.getZ();
      destino[i + 3] = v.getX();
      destino[i + 4] = v.getY();
      destino[i + 5] = v.getZ();
    }
    return fechas.length;
  }
}
