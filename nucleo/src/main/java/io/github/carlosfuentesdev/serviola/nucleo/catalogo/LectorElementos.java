package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.apache.commons.csv.CSVRecord;

/** Lee los elementos orbitales en CSV de CelesTrak y aparta las filas que no se sostienen. */
public final class LectorElementos {

  private static final List<String> COLUMNAS =
      List.of(
          "OBJECT_NAME",
          "OBJECT_ID",
          "EPOCH",
          "MEAN_MOTION",
          "ECCENTRICITY",
          "INCLINATION",
          "RA_OF_ASC_NODE",
          "ARG_OF_PERICENTER",
          "MEAN_ANOMALY",
          "NORAD_CAT_ID",
          "ELEMENT_SET_NO",
          "REV_AT_EPOCH",
          "BSTAR",
          "MEAN_MOTION_DOT",
          "MEAN_MOTION_DDOT");

  private static final Duration ANTIGUEDAD_MAXIMA = Duration.ofDays(60);
  private static final Duration ADELANTO_MAXIMO = Duration.ofDays(3);

  private LectorElementos() {}

  /** Una fila apartada y por qué. */
  public record Rechazo(String origen, long fila, String motivo) {}

  /** Elementos válidos por número de catálogo y filas apartadas. */
  public record Lectura(Map<Integer, Elementos> elementos, List<Rechazo> rechazos) {}

  public static Lectura leer(Collection<Path> ficheros, Instant ahora) throws IOException {
    var total = new Lectura(new TreeMap<>(), new ArrayList<>());
    for (Path fichero : ficheros) {
      try (Reader texto = Csv.fichero(fichero)) {
        leer(fichero.getFileName().toString(), texto, ahora, total);
      }
    }
    return total;
  }

  /** Añade a {@code destino} lo leído. Si un objeto se repite, gana el dato más reciente. */
  static void leer(String origen, Reader texto, Instant ahora, Lectura destino) throws IOException {
    try (var csv = Csv.abrir(texto, COLUMNAS)) {
      for (CSVRecord fila : csv) {
        try {
          var nuevo = elementos(fila, ahora);
          destino.elementos().merge(nuevo.norad(), nuevo, LectorElementos::masReciente);
        } catch (IllegalArgumentException | DateTimeException e) {
          destino.rechazos().add(new Rechazo(origen, fila.getRecordNumber(), e.getMessage()));
        }
      }
    }
  }

  private static Elementos masReciente(Elementos a, Elementos b) {
    return b.epoca().isAfter(a.epoca()) ? b : a;
  }

  private static Elementos elementos(CSVRecord fila, Instant ahora) {
    if (!fila.isConsistent()) {
      throw new IllegalArgumentException("número de campos distinto al de la cabecera");
    }
    var epoca = LocalDateTime.parse(fila.get("EPOCH")).toInstant(ZoneOffset.UTC);
    if (epoca.isBefore(ahora.minus(ANTIGUEDAD_MAXIMA)) || epoca.isAfter(ahora.plus(ADELANTO_MAXIMO))) {
      throw new IllegalArgumentException("época fuera de plazo: " + epoca);
    }
    return new Elementos(
        (int) entre(fila, "NORAD_CAT_ID", 1, 999_999_999),
        fila.get("OBJECT_NAME"),
        fila.get("OBJECT_ID"),
        epoca,
        entre(fila, "MEAN_MOTION", 0.01, 18),
        entre(fila, "ECCENTRICITY", 0, 0.999),
        entre(fila, "INCLINATION", 0, 180),
        entre(fila, "RA_OF_ASC_NODE", -360, 360),
        entre(fila, "ARG_OF_PERICENTER", -360, 360),
        entre(fila, "MEAN_ANOMALY", -360, 360),
        entre(fila, "BSTAR", -10, 10),
        entre(fila, "MEAN_MOTION_DOT", -10, 10),
        entre(fila, "MEAN_MOTION_DDOT", -10, 10),
        (int) entre(fila, "ELEMENT_SET_NO", 0, 1_000_000),
        (int) entre(fila, "REV_AT_EPOCH", 0, 10_000_000));
  }

  private static double entre(CSVRecord fila, String columna, double minimo, double maximo) {
    double valor = Double.parseDouble(fila.get(columna));
    if (!(valor >= minimo && valor <= maximo)) {
      throw new IllegalArgumentException(columna + " fuera de rango: " + valor);
    }
    return valor;
  }
}
