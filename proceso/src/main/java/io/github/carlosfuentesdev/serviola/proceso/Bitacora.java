package io.github.carlosfuentesdev.serviola.proceso;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Registro de todo lo dicho, en ficheros de una rama a la que solo se añade.
 *
 * <p>Cada pasada deja dos ficheros nuevos: un resumen y sus predicciones. Un intento sin datos deja uno, con el motivo. El commit es anterior a los cruces, y eso demuestra que las predicciones
 * se hicieron antes.
 */
@Component
class Bitacora {

  private static final int CABECERA_MAXIMA = 4096;

  private final Path pasadas;
  private final Path predicciones;
  private final Path fallos;

  Bitacora(Ajustes ajustes) {
    pasadas = ajustes.bitacora().resolve("pasadas");
    predicciones = ajustes.bitacora().resolve("predicciones");
    fallos = ajustes.bitacora().resolve("fallos");
  }

  void cargar(Historia historia) throws IOException, SQLException {
    historia.vaciar();
    for (Path resumen : resumenes()) {
      var pasada = Almacen.instante(resumen.getFileName().toString().replace(".json", ""));
      historia.cargarPasada(pasada, Files.readString(resumen));
      try (var csv = Files.newBufferedReader(fichero(predicciones, pasada, ".csv"))) {
        csv.mark(CABECERA_MAXIMA);
        var cabecera = csv.readLine();
        csv.reset();
        historia.cargarPredicciones(cabecera, csv);
      }
    }
    historia.reconstruirVersiones();
  }

  /** Escribe los dos ficheros de una pasada. Quien los sube comprueba que no se toca ninguno anterior. */
  void anotar(Instant pasada, String resumen, Historia historia) throws IOException, SQLException {
    var csv = fichero(predicciones, pasada, ".csv");
    var json = fichero(pasadas, pasada, ".json");
    Files.createDirectories(csv.getParent());
    Files.createDirectories(json.getParent());
    try (var destino = Files.newBufferedWriter(csv)) {
      historia.escribirPredicciones(destino);
    }
    Files.writeString(json, resumen);
  }

  /** Deja constancia de un intento que se quedó sin datos. */
  void anotarFallo(Instant momento, String intento) throws IOException {
    var fichero = fichero(fallos, momento, ".json");
    Files.createDirectories(fichero.getParent());
    Files.writeString(fichero, intento);
  }

  private List<Path> resumenes() throws IOException {
    if (!Files.isDirectory(pasadas)) {
      return List.of();
    }
    try (var todos = Files.walk(pasadas)) {
      return todos.filter(f -> f.toString().endsWith(".json")).sorted().toList();
    }
  }

  /** Por año y mes, para que ninguna carpeta crezca sin fin. */
  private static Path fichero(Path raiz, Instant pasada, String extension) {
    var sello = Almacen.sello(pasada);
    return raiz.resolve(sello.substring(0, 4)).resolve(sello.substring(4, 6)).resolve(sello + extension);
  }
}
