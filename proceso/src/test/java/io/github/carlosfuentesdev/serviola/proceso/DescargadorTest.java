package io.github.carlosfuentesdev.serviola.proceso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DescargadorTest {

  @TempDir Path carpeta;

  private Ajustes ajustes(URI servidor) {
    return new Ajustes(servidor, servidor.resolve("/gcat.tsv"), carpeta, carpeta, 1, Duration.ofHours(1), Duration.ofDays(1), "");
  }

  @Test
  void guardaElContenidoYSuHuella() throws Exception {
    try (var servidor = new CelestrakDeMentira()) {
      servidor.contenido.put(Fuente.SATCAT, "hola");
      var destino = carpeta.resolve("satcat.csv.gz");
      var recibo = new Descargador(ajustes(servidor.direccion())).descargar(Fuente.SATCAT, destino);
      assertThat(recibo.bytes()).isEqualTo(4);
      assertThat(recibo.bytesRed()).isGreaterThan(4);
      assertThat(recibo.sha256()).isEqualTo("b221d9dbb083a7f33428d7c2a3c3198ae925614d70210e28716ccaa7cd4ddb79");
      try (var texto = Csv.fichero(destino)) {
        assertThat(texto.readAllAsString()).isEqualTo("hola");
      }
    }
  }

  @ParameterizedTest
  @ValueSource(ints = {301, 403, 404, 500, 503})
  void cualquierOtraRespuestaEsUnFalloYNoDejaFichero(int codigo) throws Exception {
    try (var servidor = new CelestrakDeMentira()) {
      servidor.respuesta.put(Fuente.ACTIVOS, codigo);
      var destino = carpeta.resolve("activos.csv.gz");
      var descargador = new Descargador(ajustes(servidor.direccion()));
      assertThatThrownBy(() -> descargador.descargar(Fuente.ACTIVOS, destino))
          .isInstanceOf(IOException.class)
          .hasMessageContaining(String.valueOf(codigo));
      assertThat(servidor.peticiones).hasSize(1);
      assertThat(destino).doesNotExist();
    }
  }

  @Test
  void fueraDeEstaMaquinaSoloHttps() {
    assertThatThrownBy(() -> new Descargador(ajustes(URI.create("http://192.0.2.1")))).isInstanceOf(IllegalArgumentException.class);
  }
}
