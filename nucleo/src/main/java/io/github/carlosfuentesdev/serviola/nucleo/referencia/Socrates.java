package io.github.carlosfuentesdev.serviola.nucleo.referencia;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import java.io.IOException;
import java.io.Reader;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVRecord;

/** Lista de acercamientos de SOCRATES (CelesTrak), que se usa como examen del cribado propio. */
public final class Socrates {

  private static final List<String> COLUMNAS =
      List.of(
          "NORAD_CAT_ID_1",
          "DSE_1",
          "NORAD_CAT_ID_2",
          "DSE_2",
          "TCA",
          "TCA_RANGE",
          "TCA_RELATIVE_SPEED",
          "MAX_PROB",
          "DILUTION");

  private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

  /**
   * Un acercamiento de la lista.
   *
   * @param antiguedadA días entre la época de los datos del primer objeto y el cruce
   */
  public record Fila(
      int a,
      double antiguedadA,
      int b,
      double antiguedadB,
      Instant tca,
      double distanciaKm,
      double velocidadKms,
      double probabilidadMaxima,
      double dilucionKm) {}

  private Socrates() {}

  public static List<Fila> leer(Reader texto) throws IOException {
    var filas = new ArrayList<Fila>();
    try (var csv = Csv.abrir(texto, COLUMNAS)) {
      for (CSVRecord f : csv) {
        filas.add(
            new Fila(
                Integer.parseInt(f.get("NORAD_CAT_ID_1")),
                Double.parseDouble(f.get("DSE_1")),
                Integer.parseInt(f.get("NORAD_CAT_ID_2")),
                Double.parseDouble(f.get("DSE_2")),
                LocalDateTime.parse(f.get("TCA"), FECHA).toInstant(ZoneOffset.UTC),
                Double.parseDouble(f.get("TCA_RANGE")),
                Double.parseDouble(f.get("TCA_RELATIVE_SPEED")),
                Double.parseDouble(f.get("MAX_PROB")),
                Double.parseDouble(f.get("DILUTION"))));
      }
    }
    return List.copyOf(filas);
  }

  /**
   * Época de los datos que usó SOCRATES para cada objeto, deducida de su antigüedad.
   *
   * <p>La antigüedad viene con tres decimales de día, unos 86 segundos: se toma la mediana de todas sus filas.
   */
  static Map<Integer, Instant> epocas(List<Fila> filas) {
    var porObjeto = new HashMap<Integer, List<Long>>();
    for (Fila f : filas) {
      porObjeto.computeIfAbsent(f.a(), k -> new ArrayList<>()).add(epocaMs(f.tca(), f.antiguedadA()));
      porObjeto.computeIfAbsent(f.b(), k -> new ArrayList<>()).add(epocaMs(f.tca(), f.antiguedadB()));
    }
    var epocas = new HashMap<Integer, Instant>();
    porObjeto.forEach(
        (id, ms) -> {
          ms.sort(null);
          epocas.put(id, Instant.ofEpochMilli(ms.get(ms.size() / 2)));
        });
    return epocas;
  }

  private static long epocaMs(Instant tca, double dias) {
    return tca.toEpochMilli() - Math.round(dias * 86_400_000);
  }
}
