package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;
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

  /** Abre un fichero, comprimido o no según su nombre. */
  public static Reader fichero(Path ruta) throws IOException {
    if (!ruta.toString().endsWith(".gz")) {
      return Files.newBufferedReader(ruta, StandardCharsets.UTF_8);
    }
    var bytes = Files.newInputStream(ruta);
    try {
      return new BufferedReader(new InputStreamReader(new GZIPInputStream(bytes, 1 << 16), StandardCharsets.UTF_8));
    } catch (IOException e) {
      bytes.close();
      throw e;
    }
  }
}
