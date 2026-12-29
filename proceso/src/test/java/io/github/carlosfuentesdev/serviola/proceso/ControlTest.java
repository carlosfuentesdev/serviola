package io.github.carlosfuentesdev.serviola.proceso;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.LectorElementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ControlTest {

  private static final Instant EPOCA = Instant.parse("2026-12-29T10:00:00Z");
  private static final Instant AHORA = EPOCA.plus(Duration.ofHours(5));

  @TempDir Path carpeta;
  private LectorElementos.Lectura lectura;
  private Satcat satcat;

  @BeforeEach
  void leer() throws IOException {
    var cielo = new CieloDePrueba(EPOCA);
    var fichero = Files.writeString(carpeta.resolve("activos.csv"), cielo.activos);
    lectura = LectorElementos.leer(List.of(fichero), AHORA);
    satcat = Satcat.leer(new StringReader(cielo.satcat));
  }

  @Test
  void unCatalogoNormalPasa() {
    assertThat(Control.problemas(lectura, satcat, AHORA, 3, null)).isEmpty();
    assertThat(Control.problemas(lectura, satcat, AHORA, 3, 3)).isEmpty();
  }

  @Test
  void faltanObjetosOCambianDemasiado() {
    assertThat(Control.problemas(lectura, satcat, AHORA, 4, null)).singleElement().asString().contains("Solo hay 3 objetos");
    assertThat(Control.problemas(lectura, satcat, AHORA, 3, 4)).singleElement().asString().contains("Había 4 objetos y ahora hay 3");
  }

  @Test
  void unCatalogoViejoNoVale() {
    assertThat(Control.problemas(lectura, satcat, EPOCA.plus(Duration.ofDays(5)), 3, null))
        .singleElement().asString().contains("más de 5,0 días".replace(',', String.format("%.1f", 0.5).charAt(1)));
  }

  @Test
  void demasiadasFilasApartadas() {
    lectura.rechazos().add(new LectorElementos.Rechazo("activos.csv", 7, "Excentricidad fuera de rango"));
    assertThat(Control.problemas(lectura, satcat, AHORA, 3, null)).singleElement().asString().contains("Excentricidad fuera de rango");
  }

  @Test
  void sinDatosDeLosVigilados() {
    lectura.elementos().remove(CieloDePrueba.VIGILADO);
    assertThat(Control.problemas(lectura, satcat, AHORA, 2, null)).singleElement().asString().contains("Solo 1 de los 2 satélites vigilados");
  }
}
