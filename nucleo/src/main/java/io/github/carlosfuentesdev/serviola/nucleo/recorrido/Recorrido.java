package io.github.carlosfuentesdev.serviola.nucleo.recorrido;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.orekit.propagation.analytical.tle.TLEPropagator;

/** Por dónde pasa un objeto alrededor de un cruce, visto desde la Tierra. Solo para dibujarlo. */
public final class Recorrido {

  public static final int PASO_SEGUNDOS = 180;

  /** Media vuelta a la Tierra antes y media después. */
  public static final int PASOS_A_CADA_LADO = 15;

  private static final Instant J2000 = Instant.parse("2000-01-01T12:00:00Z");
  private static final double SEGUNDOS_POR_SIGLO = 36525 * 86400.0;

  private Recorrido() {}

  /** Posiciones seguidas (x, y, z, x, y, z…) en kilómetros enteros, sobre ejes que giran con la Tierra. */
  public static int[] alrededor(Elementos objeto, Instant cruce) {
    var orbita = TLEPropagator.selectExtrapolator(objeto.tle(), Tiempo.TEME);
    var recorrido = new int[3 * (2 * PASOS_A_CADA_LADO + 1)];
    for (int i = 0; i <= 2 * PASOS_A_CADA_LADO; i++) {
      var t = cruce.plusSeconds((long) (i - PASOS_A_CADA_LADO) * PASO_SEGUNDOS);
      var p = orbita.getPVCoordinates(Tiempo.fecha(t)).getPosition();
      double giro = Math.toRadians(giroTerrestre(t));
      double coseno = Math.cos(giro);
      double seno = Math.sin(giro);
      recorrido[3 * i] = km(coseno * p.getX() + seno * p.getY());
      recorrido[3 * i + 1] = km(coseno * p.getY() - seno * p.getX());
      recorrido[3 * i + 2] = km(p.getZ());
    }
    return recorrido;
  }

  /** Grados que ha girado la Tierra (tiempo sidéreo medio de Greenwich, IAU 1982). Toma UTC por UT1: menos de un segundo de error. */
  static double giroTerrestre(Instant t) {
    double siglos = J2000.until(t, ChronoUnit.NANOS) / 1e9 / SEGUNDOS_POR_SIGLO;
    double segundos =
        67310.54841 + (876600 * 3600.0 + 8640184.812866) * siglos + 0.093104 * siglos * siglos - 6.2e-6 * siglos * siglos * siglos;
    double grados = segundos / Duration.ofDays(1).toSeconds() * 360 % 360;
    return grados < 0 ? grados + 360 : grados;
  }

  private static int km(double metros) {
    return (int) Math.round(metros / 1000);
  }
}
