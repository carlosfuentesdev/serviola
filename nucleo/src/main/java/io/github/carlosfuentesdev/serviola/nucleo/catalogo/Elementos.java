package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Duration;
import java.time.Instant;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEConstants;

/**
 * Elementos orbitales medios de un objeto, tal como los publica CelesTrak en CSV.
 *
 * <p>Ángulos en grados y movimiento medio en vueltas al día. Las dos derivadas llevan la misma escala que las líneas TLE.
 *
 * @param norad número de catálogo; puede pasar de 99999
 */
public record Elementos(
    int norad,
    String nombre,
    String internacional,
    Instant epoca,
    double movimientoMedio,
    double excentricidad,
    double inclinacion,
    double nodo,
    double argumentoPerigeo,
    double anomaliaMedia,
    double bstar,
    double derivada1,
    double derivada2,
    int conjunto,
    int vuelta) {

  private static final double VUELTAS_DIA = Math.PI / 43200.0;

  /**
   * Los mismos elementos como TLE de Orekit.
   *
   * <p>Se usa el constructor de campos sueltos porque el formato de dos líneas no admite todos los números de seis cifras.
   */
  public TLE tle() {
    var lanzamiento = Lanzamiento.de(internacional);
    return new TLE(
        norad,
        'U',
        lanzamiento.anio(),
        lanzamiento.numero(),
        lanzamiento.pieza(),
        TLE.DEFAULT,
        conjunto,
        Tiempo.fecha(epoca),
        movimientoMedio * VUELTAS_DIA,
        derivada1 * Math.PI / 1.86624e9,
        derivada2 * Math.PI / 5.3747712e13,
        excentricidad,
        Math.toRadians(inclinacion),
        Math.toRadians(argumentoPerigeo),
        Math.toRadians(nodo),
        Math.toRadians(anomaliaMedia),
        vuelta,
        bstar,
        Tiempo.UTC);
  }

  /** Semieje mayor en kilómetros. */
  public double semiejeKm() {
    double n = movimientoMedio * VUELTAS_DIA;
    return Math.cbrt(TLEConstants.MU / (n * n)) / 1000;
  }

  /** Distancia máxima al centro de la Tierra, en kilómetros. */
  public double radioApogeoKm() {
    return semiejeKm() * (1 + excentricidad);
  }

  /** Distancia mínima al centro de la Tierra, en kilómetros. */
  public double radioPerigeoKm() {
    return semiejeKm() * (1 - excentricidad);
  }

  /** Días entre la época de los datos y un instante. */
  public double antiguedadDias(Instant instante) {
    return Duration.between(epoca, instante).toNanos() / 86400e9;
  }

  private record Lanzamiento(int anio, int numero, String pieza) {
    private static final Lanzamiento DESCONOCIDO = new Lanzamiento(0, 0, "");

    static Lanzamiento de(String internacional) {
      if (internacional == null || !internacional.matches("\\d{4}-\\d{3}[A-Z]{1,3}")) {
        return DESCONOCIDO;
      }
      return new Lanzamiento(
          Integer.parseInt(internacional.substring(0, 4)),
          Integer.parseInt(internacional.substring(5, 8)),
          internacional.substring(8));
    }
  }
}
