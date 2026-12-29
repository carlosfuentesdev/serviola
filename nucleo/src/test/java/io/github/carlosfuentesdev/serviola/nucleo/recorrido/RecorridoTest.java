package io.github.carlosfuentesdev.serviola.nucleo.recorrido;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RecorridoTest {

  /** Ejemplo 3-15 de Vallado, Fundamentals of Astrodynamics and Applications. */
  @Test
  void giroDeLaTierraDelLibroDeReferencia() {
    assertThat(Recorrido.giroTerrestre(Instant.parse("2004-04-06T07:51:27.946Z"))).isCloseTo(312.8098943, within(1e-5));
  }

  /** Un satélite geoestacionario está quieto para quien lo mira desde la Tierra. */
  @Test
  void elGeoestacionarioNoSeMueve() {
    var cruce = Instant.parse("2026-12-30T00:00:00Z");
    var fijo = new Elementos(1, "FIJO", "2026-001A", cruce, 1.00273791, 1e-5, 0.01, 0, 0, 100, 0, 0, 0, 999, 1);
    int[] r = Recorrido.alrededor(fijo, cruce);
    assertThat(r).hasSize(93);
    assertThat(Math.hypot(r[0], r[1])).isCloseTo(42164, within(50.0));
    for (int i = 3; i < r.length; i += 3) {
      assertThat(Math.hypot(r[i] - r[0], r[i + 1] - r[1])).isLessThan(20);
    }
  }
}
