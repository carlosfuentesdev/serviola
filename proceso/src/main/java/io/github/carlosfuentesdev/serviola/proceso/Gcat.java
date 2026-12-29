package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.FormatoInesperado;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Medidas;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * El catálogo con el tamaño de los objetos. Cambia poco: se pide como mucho una vez por semana, y solo se baja si es otro.
 *
 * <p>Si falla, la pasada sigue con el que ya había o con tamaños supuestos.
 */
@Component
class Gcat {

  private static final Logger LOG = LoggerFactory.getLogger(Gcat.class);
  private static final Duration CADA = Duration.ofDays(7);
  private static final Duration TRAS_UN_FALLO = Duration.ofDays(1);

  /**
   * Lo que se sabe de la última descarga.
   *
   * @param siguiente antes de este momento no se vuelve a pedir
   * @param recibo del fichero que se está usando; nulo si nunca se ha conseguido
   */
  record Estado(Instant siguiente, Descargador.Recibo recibo) {}

  private final Ajustes ajustes;
  private final Descargador descargador;
  private final JsonMapper json;
  private final Path carpeta;

  Gcat(Ajustes ajustes, Descargador descargador, JsonMapper json) {
    this.ajustes = ajustes;
    this.descargador = descargador;
    this.json = json;
    this.carpeta = ajustes.datos().resolve("gcat");
  }

  void actualizar(Instant ahora) throws IOException, InterruptedException {
    var estado = estado();
    if (ahora.isBefore(estado.siguiente())) {
      return;
    }
    Files.createDirectories(carpeta);
    var recibo = recibo();
    var nuevo = carpeta.resolve("nuevo.tsv.gz");
    try {
      var recibido = descargador.siHaCambiado("gcat", ajustes.gcat(), recibo == null ? null : recibo.etiqueta(), nuevo);
      if (recibido.isPresent()) {
        int cuantas = leer(nuevo).cuantas();
        if (cuantas < ajustes.minimoObjetos()) {
          throw new FormatoInesperado("Solo trae " + cuantas + " tamaños");
        }
        Files.move(nuevo, fichero(), StandardCopyOption.REPLACE_EXISTING);
        recibo = recibido.get();
      }
      json.writeValue(apuntado(), new Estado(ahora.plus(CADA), recibo));
    } catch (IOException | FormatoInesperado | UncheckedIOException e) {
      LOG.warn("Se sigue con los tamaños que había: {}", e.getMessage());
      Files.deleteIfExists(nuevo);
      json.writeValue(apuntado(), new Estado(ahora.plus(TRAS_UN_FALLO), recibo));
    }
  }

  Medidas medidas() throws IOException {
    return Files.exists(fichero()) ? leer(fichero()) : Medidas.ninguna();
  }

  /** Nulo si no hay fichero. */
  Descargador.Recibo recibo() {
    return Files.exists(fichero()) ? estado().recibo() : null;
  }

  private Estado estado() {
    return Files.exists(apuntado()) ? json.readValue(apuntado(), Estado.class) : new Estado(Instant.EPOCH, null);
  }

  private static Medidas leer(Path fichero) throws IOException {
    try (var texto = Csv.fichero(fichero)) {
      return Medidas.leer(texto);
    }
  }

  private Path fichero() {
    return carpeta.resolve("satcat.tsv.gz");
  }

  private Path apuntado() {
    return carpeta.resolve("estado.json");
  }
}
