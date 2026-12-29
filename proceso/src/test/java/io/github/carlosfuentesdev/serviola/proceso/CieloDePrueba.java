package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.LectorElementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Un cielo inventado en el que sí pasa algo.
 *
 * <p>Dos satélites vigilados y varios objetos dan vueltas a la misma altura y con la misma inclinación. Sus órbitas se cortan, y cada pareja llega al
 * corte a la vez, vuelta tras vuelta.
 */
final class CieloDePrueba {

  static final int VIGILADO = 90001;
  private static final double INCLINACION = 97.5;
  private static final DateTimeFormatter EPOCA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS").withZone(ZoneOffset.UTC);
  private static final DateTimeFormatter TCA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS").withZone(ZoneOffset.UTC);
  private static final String CABECERA =
      "OBJECT_NAME,OBJECT_ID,EPOCH,MEAN_MOTION,ECCENTRICITY,INCLINATION,RA_OF_ASC_NODE,ARG_OF_PERICENTER,MEAN_ANOMALY,EPHEMERIS_TYPE,"
          + "CLASSIFICATION_TYPE,NORAD_CAT_ID,ELEMENT_SET_NO,REV_AT_EPOCH,BSTAR,MEAN_MOTION_DOT,MEAN_MOTION_DDOT\n";

  /** El de los satélites vigilados viene del catálogo; el del Starlink, también, pero dudoso. */
  static final String GCAT =
      """
      #JCAT\tSatcat\tLength\tLFlag\tDiameter\tDFlag\tSpan\tSpanFlag
      S1\t90001\t1.0\t\t1.0\t\t6.0\t
      S2\t90002\t0.3\t\t0.1\t\t0.3\t
      S3\t90003\t0.3\t?\t4.1\t\t29.0\t?
      S5\t90005\t7.0\t\t2.0\t\t7.0\t
      S6\t90006\t7.0\t\t2.0\t\t7.0\t
      """;

  private final Instant epoca;
  final String activos;
  final String restos;
  final String cohetes;
  final String satcat;

  CieloDePrueba(Instant epoca) {
    this.epoca = epoca;
    // El primero llega al corte con el segundo en su punto más alto. Los demás, un poco antes o un poco después.
    activos =
        CABECERA
            + objeto("VIGILADO UNO", VIGILADO, 0, alCorte(40))
            + objeto("VIGILADO DOS", 90002, 120, 10)
            + objeto("STARLINK-9999", 90003, 40, 180 - alCorte(40));
    restos = CABECERA + objeto("COSAS DEB", 90004, 80, 180 - alCorte(80) + alCorte(40) - alCorte(80) + 0.01);
    cohetes = CABECERA + objeto("COSAS R/B", 90005, 200, 77);
    satcat =
        "OBJECT_NAME,OBJECT_ID,NORAD_CAT_ID,OBJECT_TYPE,OPS_STATUS_CODE,OWNER,LAUNCH_DATE,DECAY_DATE,RCS,ORBIT_CENTER\n"
            + "VIGILADO UNO,2024-001A,90001,PAY,+,SPN,2024-01-01,,,EA\n"
            + "VIGILADO DOS,2024-001B,90002,PAY,+,SPN,2024-01-01,,0.5,EA\n"
            + "STARLINK-9999,2024-001C,90003,PAY,+,US,2024-01-01,,,EA\n"
            + "COSAS DEB,2024-001D,90004,DEB,,CIS,2024-01-01,,0.01,EA\n"
            + "COSAS R/B,2024-001E,90005,R/B,,CIS,2024-01-01,,3.2,EA\n";
  }

  /** Dónde está, en su órbita, el corte más alto de dos planos separados esos grados. */
  private static double alCorte(double separacion) {
    double longitud = Math.toRadians(90 + separacion / 2);
    double u = Math.toDegrees(Math.atan2(Math.sin(longitud) / Math.cos(Math.toRadians(INCLINACION)), Math.cos(longitud)));
    return (u + 360) % 360;
  }

  private String objeto(String nombre, int norad, double nodo, double anomalia) {
    return String.format(
        Locale.ROOT, "%s,2024-001A,%s,15.1,.0000001,%s,%.4f,0,%.6f,0,U,%d,999,1000,.0001,.00001,0%n",
        nombre, EPOCA.format(epoca), INCLINACION, nodo, ((anomalia % 360) + 360) % 360, norad);
  }

  /** La lista que daría SOCRATES con estos mismos datos. */
  String socrates(Path carpeta) throws IOException {
    var ficheros = List.of(carpeta.resolve("a.csv"), carpeta.resolve("b.csv"), carpeta.resolve("c.csv"));
    Files.writeString(ficheros.get(0), activos);
    Files.writeString(ficheros.get(1), restos);
    Files.writeString(ficheros.get(2), cohetes);
    var catalogo = LectorElementos.leer(ficheros, epoca).elementos();
    var cruces =
        new Cribador(Cribador.Ajustes.HABITUALES).cribar(Set.of(VIGILADO, 90002), catalogo, epoca, Duration.ofDays(8)).acercamientos();
    var csv = new StringBuilder("NORAD_CAT_ID_1,OBJECT_NAME_1,DSE_1,NORAD_CAT_ID_2,OBJECT_NAME_2,DSE_2,TCA,TCA_RANGE,TCA_RELATIVE_SPEED,MAX_PROB,DILUTION\n");
    for (Acercamiento c : cruces) {
      double edad = Duration.between(epoca, c.tca()).toMillis() / 86_400_000.0;
      csv.append(
          String.format(
              Locale.ROOT, "%d,A,%.3f,%d,B,%.3f,%s,%.3f,%.3f,1E-06,0.1%n",
              c.principal(), edad, c.otro(), edad, TCA.format(c.tca()), c.distanciaKm(), c.velocidadKms()));
    }
    return csv.toString();
  }
}
