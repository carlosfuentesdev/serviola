package io.github.carlosfuentesdev.serviola.proceso;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class GcatTest {

  private static final Instant HOY = Instant.parse("2026-12-30T05:00:00Z");

  @TempDir Path carpeta;
  private CelestrakDeMentira servidor;
  private Gcat gcat;

  @BeforeEach
  void preparar() throws IOException {
    servidor = new CelestrakDeMentira();
    servidor.gcat = CieloDePrueba.GCAT;
    var uri = servidor.direccion();
    var ajustes = new Ajustes(uri, uri.resolve("/gcat.tsv"), carpeta, carpeta, 5, Duration.ofHours(1), Duration.ofDays(1), "");
    gcat = new Gcat(ajustes, new Descargador(ajustes), JsonMapper.builder().build());
  }

  @AfterEach
  void recoger() {
    servidor.close();
  }

  @Test
  void sePideUnaVezPorSemanaYSoloSeBajaSiHaCambiado() throws Exception {
    gcat.actualizar(HOY);
    gcat.actualizar(HOY.plus(Duration.ofDays(6)));
    assertThat(servidor.peticionesGcat).containsExactly("");
    var primero = gcat.recibo();

    gcat.actualizar(HOY.plus(Duration.ofDays(8)));
    assertThat(servidor.peticionesGcat).containsExactly("", primero.etiqueta());
    assertThat(gcat.recibo()).isEqualTo(primero);

    servidor.gcat = CieloDePrueba.GCAT.replace("6.0", "8.0");
    gcat.actualizar(HOY.plus(Duration.ofDays(16)));
    assertThat(gcat.recibo().sha256()).isNotEqualTo(primero.sha256());
    assertThat(gcat.medidas().de(CieloDePrueba.VIGILADO).mayorM()).isEqualTo(8);
  }

  @Test
  void siFallaSeSigueConLoQueHabia() throws Exception {
    servidor.respuestaGcat = 503;
    gcat.actualizar(HOY);
    gcat.actualizar(HOY.plus(Duration.ofHours(12)));
    assertThat(servidor.peticionesGcat).hasSize(1);
    assertThat(gcat.recibo()).isNull();
    assertThat(gcat.medidas().cuantas()).isZero();

    servidor.respuestaGcat = 200;
    gcat.actualizar(HOY.plus(Duration.ofDays(2)));
    assertThat(gcat.medidas().cuantas()).isEqualTo(5);

    servidor.gcat = "<html>Mantenimiento</html>";
    gcat.actualizar(HOY.plus(Duration.ofDays(10)));
    assertThat(gcat.medidas().cuantas()).isEqualTo(5);
    assertThat(gcat.recibo()).isNotNull();
  }
}
