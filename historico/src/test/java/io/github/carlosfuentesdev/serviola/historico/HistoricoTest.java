package io.github.carlosfuentesdev.serviola.historico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HistoricoTest {

  /** Vanguard 1, el ejemplo del informe Spacetrack y de Vallado. */
  private static final String L1 = "1 00005U 58002B   00179.78495062  .00000023  00000-0  28098-4 0  4753";

  private static final String L2 = "2 00005  34.2682 348.7242 1859667 331.7664  19.3264 10.82419157413667";

  @Test
  void leeElFormatoAntiguo() {
    var e = Foto.objeto("VANGUARD 1  ", L1, L2);
    assertThat(e.norad()).isEqualTo(5);
    assertThat(e.nombre()).isEqualTo("VANGUARD 1");
    assertThat(Duration.between(Instant.parse("2000-06-27T18:50:19.733568Z"), e.epoca()).abs()).isLessThan(Duration.ofMillis(1));
    assertThat(e.excentricidad()).isEqualTo(0.1859667);
    assertThat(e.movimientoMedio()).isEqualTo(10.82419157);
    assertThat(e.bstar()).isCloseTo(2.8098e-5, within(1e-12));
    assertThatIllegalArgumentException().isThrownBy(() -> Foto.objeto("X", L1, L2.replace("00005", "00006")));
  }

  @Test
  void elErrorInterpolaEntreTramosYNoInventaFuera() {
    var t = new ErrorMedido.Tabla(new double[] {1, 3}, new double[][] {{1, 10, 2}, {3, 30, 4}}, null, null);
    assertThat(t.a(0.5).radialKm()).isEqualTo(1);
    assertThat(t.a(2).transversalKm()).isCloseTo(20, within(1e-9));
    assertThat(t.a(9).normalKm()).isEqualTo(4);
  }

  @Test
  void laUltimaFotoEsLaDeAntesDelCruce() {
    var fotos = List.of(0, 1, 2).stream().map(d -> new Foto(Instant.EPOCH.plus(Duration.ofDays(d)), Map.of())).toList();
    assertThat(Historico.ultimaAntesDe(fotos, Instant.EPOCH.plus(Duration.ofHours(36)))).isEqualTo(fotos.get(1));
  }
}
