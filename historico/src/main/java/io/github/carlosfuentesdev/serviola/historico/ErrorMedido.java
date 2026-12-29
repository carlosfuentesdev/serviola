package io.github.carlosfuentesdev.serviola.historico;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Incertidumbre.Sigmas;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.orekit.errors.OrekitException;
import org.orekit.propagation.analytical.tle.TLEPropagator;

/** Cuánto se aleja lo que decía una foto vieja de lo que dice otra más nueva, según los días que pasan entre los dos datos. */
final class ErrorMedido {

  /** Límites, en días, de cada tramo. */
  static final double[] TRAMOS = {0.3, 0.8, 1.5, 2.5, 3.5, 5.5, 8};

  private static final int MUESTRA = 2000;

  /** Percentil 68 de cada tramo y eje: es el equivalente a un error típico. */
  record Tabla(double[] dias, double[][] sigmas, double[][] p95, int[] casos) {
    Sigmas a(double dias) {
      double d = Math.abs(dias);
      int ultimo = this.dias.length - 1;
      if (d <= this.dias[0]) {
        return de(sigmas[0]);
      }
      if (d >= this.dias[ultimo]) {
        return de(sigmas[ultimo]);
      }
      int i = 1;
      while (this.dias[i] < d) {
        i++;
      }
      double f = (d - this.dias[i - 1]) / (this.dias[i] - this.dias[i - 1]);
      var s = new double[3];
      for (int eje = 0; eje < 3; eje++) {
        s[eje] = sigmas[i - 1][eje] + f * (sigmas[i][eje] - sigmas[i - 1][eje]);
      }
      return de(s);
    }

    private static Sigmas de(double[] s) {
      return new Sigmas(s[0], s[1], s[2]);
    }
  }

  private ErrorMedido() {}

  static boolean esStarlink(Elementos e) {
    return e.nombre().startsWith("STARLINK");
  }

  static Tabla medir(List<Foto> fotos, boolean starlink) {
    List<List<double[]>> porTramo = new ArrayList<>();
    for (int t = 1; t < TRAMOS.length; t++) {
      porTramo.add(new ArrayList<>());
    }
    var azar = new Random(0);
    for (int i = 0; i < fotos.size(); i += 4) {
      var vieja = fotos.get(i);
      var elegidos = new ArrayList<>(vieja.objetos().values().stream().filter(e -> esStarlink(e) == starlink && e.movimientoMedio() > 11).toList());
      Collections.sort(elegidos, (a, b) -> Integer.compare(a.norad(), b.norad()));
      Collections.shuffle(elegidos, azar);
      for (int k = 1; k <= 7 && i + k < fotos.size(); k++) {
        var nueva = fotos.get(i + k);
        for (var antes : elegidos.subList(0, Math.min(MUESTRA, elegidos.size()))) {
          var despues = nueva.objetos().get(antes.norad());
          if (despues == null) {
            continue;
          }
          double dias = antes.antiguedadDias(despues.epoca());
          for (int t = 1; t < TRAMOS.length; t++) {
            if (dias >= TRAMOS[t - 1] && dias < TRAMOS[t]) {
              var error = error(antes, despues);
              if (error != null) {
                porTramo.get(t - 1).add(new double[] {dias, error[0], error[1], error[2]});
              }
            }
          }
        }
      }
    }
    int n = porTramo.size();
    var tabla = new Tabla(new double[n], new double[n][3], new double[n][3], new int[n]);
    for (int t = 0; t < n; t++) {
      var casos = porTramo.get(t);
      tabla.dias[t] = percentil(casos, 0, 0.5);
      tabla.casos[t] = casos.size();
      for (int eje = 0; eje < 3; eje++) {
        tabla.sigmas[t][eje] = percentil(casos, eje + 1, 0.683);
        tabla.p95[t][eje] = percentil(casos, eje + 1, 0.95);
      }
    }
    return tabla;
  }

  /** Error en kilómetros en altura, a lo largo de la órbita y de lado. Nulo si alguna de las dos órbitas no se puede calcular. */
  private static double[] error(Elementos antes, Elementos despues) {
    try {
      var t = Tiempo.fecha(despues.epoca());
      var a = TLEPropagator.selectExtrapolator(antes.tle(), Tiempo.TEME).getPVCoordinates(t);
      var b = TLEPropagator.selectExtrapolator(despues.tle(), Tiempo.TEME).getPVCoordinates(t);
      var radial = b.getPosition().normalize();
      var normal = Vector3D.crossProduct(b.getPosition(), b.getVelocity()).normalize();
      var d = a.getPosition().subtract(b.getPosition());
      return new double[] {
        Math.abs(d.dotProduct(radial)) / 1000,
        Math.abs(d.dotProduct(Vector3D.crossProduct(normal, radial))) / 1000,
        Math.abs(d.dotProduct(normal)) / 1000
      };
    } catch (OrekitException e) {
      return null;
    }
  }

  static double percentil(List<double[]> casos, int columna, double parte) {
    if (casos.isEmpty()) {
      return Double.NaN;
    }
    double[] v = casos.stream().mapToDouble(c -> c[columna]).toArray();
    Arrays.sort(v);
    return v[(int) Math.min(v.length - 1, Math.floor(parte * v.length))];
  }

  static String enCsv(String grupo, Tabla t) {
    var s = new StringBuilder();
    for (int i = 0; i < t.dias.length; i++) {
      s.append(
          String.format(
              Locale.ROOT, "%s,%.2f,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
              grupo, t.dias[i], t.casos[i], t.sigmas[i][0], t.sigmas[i][1], t.sigmas[i][2], t.p95[i][0], t.p95[i][1], t.p95[i][2]));
    }
    return s.toString();
  }
}
