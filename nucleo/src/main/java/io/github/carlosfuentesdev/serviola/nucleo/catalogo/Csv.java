package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;

/** Lectura de CSV descargados: si falta una columna no se lee ni una fila. */
public final class Csv {

  private static final CSVFormat FORMATO =
      CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).setTrim(true).get();

  private Csv() {}

  public static CSVParser abrir(Reader texto, List<String> columnas) throws IOException {
    var csv = CSVParser.parse(texto, FORMATO);
    var faltan = columnas.stream().filter(c -> !csv.getHeaderMap().containsKey(c)).toList();
    if (!faltan.isEmpty()) {
      csv.close();
      throw new FormatoInesperado("Faltan columnas: " + String.join(", ", faltan));
    }
    return csv;
  }

  public static Reader fichero(Path ruta) throws IOException {
    return Files.newBufferedReader(ruta, StandardCharsets.UTF_8);
  }
}
