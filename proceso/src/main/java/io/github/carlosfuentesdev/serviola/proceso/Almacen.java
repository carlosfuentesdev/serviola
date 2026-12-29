package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.LectorElementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.referencia.Socrates;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.util.FileSystemUtils;
import tools.jackson.databind.json.JsonMapper;

/** Lo descargado, en una carpeta por pasada. Vive en la caché de Actions, nunca en el repo ni en la web. */
@Component
class Almacen {

  private static final DateTimeFormatter SELLO =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private static final Pattern CARPETA = Pattern.compile("\\d{8}T\\d{6}Z");

  private final Path crudo;
  private final Path cuarentena;
  private final JsonMapper json;

  Almacen(Ajustes ajustes, JsonMapper json) {
    this.crudo = ajustes.datos().resolve("crudo");
    this.cuarentena = ajustes.datos().resolve("cuarentena");
    this.json = json;
  }

  static String sello(Instant pasada) {
    return SELLO.format(pasada);
  }

  static Instant instante(String sello) {
    return Instant.from(SELLO.parse(sello));
  }

  boolean tiene(Instant pasada, Fuente fuente) {
    return Files.exists(fichero(pasada, fuente));
  }

  void guardar(Instant pasada, Fuente fuente, Descargador descargador) throws IOException, InterruptedException {
    Files.createDirectories(carpeta(pasada));
    var recibo = descargador.descargar(fuente, fichero(pasada, fuente));
    json.writeValue(recibo(pasada, fuente), recibo);
  }

  List<Descargador.Recibo> recibos(Instant pasada) {
    var recibos = new ArrayList<Descargador.Recibo>();
    for (Fuente fuente : Fuente.values()) {
      if (Files.exists(recibo(pasada, fuente))) {
        recibos.add(json.readValue(recibo(pasada, fuente), Descargador.Recibo.class));
      }
    }
    return recibos;
  }

  LectorElementos.Lectura elementos(Instant pasada) throws IOException {
    return LectorElementos.leer(Fuente.ELEMENTOS.stream().map(f -> fichero(pasada, f)).toList(), pasada);
  }

  Satcat satcat(Instant pasada) throws IOException {
    try (var texto = Csv.fichero(fichero(pasada, Fuente.SATCAT))) {
      return Satcat.leer(texto);
    }
  }

  List<Socrates.Fila> socrates(Instant pasada) throws IOException {
    try (var texto = Csv.fichero(fichero(pasada, Fuente.SOCRATES))) {
      return Socrates.leer(texto);
    }
  }

  /** Pasadas con el catálogo completo, de la más reciente a la más antigua. */
  List<Instant> fotos() throws IOException {
    return carpetas().stream()
        .map(c -> instante(c.getFileName().toString()))
        .filter(p -> Fuente.ELEMENTOS.stream().allMatch(f -> tiene(p, f)))
        .sorted(Comparator.reverseOrder())
        .toList();
  }

  void olvidarAntesDe(Instant limite) throws IOException {
    for (Path carpeta : carpetas()) {
      if (instante(carpeta.getFileName().toString()).isBefore(limite)) {
        FileSystemUtils.deleteRecursively(carpeta);
      }
    }
  }

  /** Aparta los ficheros de una pasada para mirarlos con calma. Solo se conserva la última. */
  void apartar(Instant pasada) throws IOException {
    FileSystemUtils.deleteRecursively(cuarentena);
    Files.move(carpeta(pasada), cuarentena);
  }

  private List<Path> carpetas() throws IOException {
    if (!Files.isDirectory(crudo)) {
      return List.of();
    }
    try (var lista = Files.list(crudo)) {
      return lista.filter(c -> CARPETA.matcher(c.getFileName().toString()).matches()).toList();
    }
  }

  private Path carpeta(Instant pasada) {
    return crudo.resolve(sello(pasada));
  }

  private Path fichero(Instant pasada, Fuente fuente) {
    return carpeta(pasada).resolve(fuente.nombre + ".csv.gz");
  }

  private Path recibo(Instant pasada, Fuente fuente) {
    return carpeta(pasada).resolve(fuente.nombre + ".json");
  }
}
