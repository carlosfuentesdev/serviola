package io.github.carlosfuentesdev.serviola.historico;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** El catálogo tal como estaba en un momento, en el formato antiguo de nombre y dos líneas. */
record Foto(Instant momento, Map<Integer, Elementos> objetos) {

  /** El fichero se llama como los segundos desde 1970 en que se guardó. */
  static Foto leer(Path fichero) throws IOException {
    var momento = Instant.ofEpochSecond(Long.parseLong(fichero.getFileName().toString().replace(".txt", "")));
    var objetos = new HashMap<Integer, Elementos>();
    List<String> lineas = Files.readAllLines(fichero);
    for (int i = 0; i + 2 < lineas.size(); i += 3) {
      // Los números de seis cifras no caben en este formato y llegan con una letra. No hay ninguno de los que se siguen aquí.
      if (Character.isLetter(lineas.get(i + 1).charAt(2))) {
        continue;
      }
      var e = objeto(lineas.get(i), lineas.get(i + 1), lineas.get(i + 2));
      objetos.put(e.norad(), e);
    }
    return new Foto(momento, objetos);
  }

  static Elementos objeto(String nombre, String l1, String l2) {
    int norad = Integer.parseInt(l1.substring(2, 7).strip());
    if (!l1.startsWith("1 ") || !l2.startsWith("2 ") || norad != Integer.parseInt(l2.substring(2, 7).strip())) {
      throw new IllegalArgumentException("Líneas descolocadas en " + nombre);
    }
    int anio = Integer.parseInt(l1.substring(18, 20));
    var enero = LocalDate.of(anio < 57 ? 2000 + anio : 1900 + anio, 1, 1).atStartOfDay().toInstant(ZoneOffset.UTC);
    var epoca = enero.plus(Duration.ofNanos(Math.round((numero(l1, 20, 32) - 1) * 86400e6) * 1000));
    double bstar = Double.parseDouble(l1.substring(53, 54).strip() + "." + l1.substring(54, 59).strip() + "e" + l1.substring(59, 61).strip());
    return new Elementos(
        norad,
        nombre.strip(),
        "",
        epoca,
        numero(l2, 52, 63),
        Double.parseDouble("." + l2.substring(26, 33).strip()),
        numero(l2, 8, 16),
        numero(l2, 17, 25),
        numero(l2, 34, 42),
        numero(l2, 43, 51),
        bstar,
        0,
        0,
        0,
        0);
  }

  private static double numero(String linea, int desde, int hasta) {
    return Double.parseDouble(linea.substring(desde, hasta).strip());
  }
}
