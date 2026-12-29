package io.github.carlosfuentesdev.serviola.nucleo.alerta;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.carlosfuentesdev.serviola.nucleo.alerta.Enlazador.Conocida;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.orekit.utils.PVCoordinates;

class EnlazadorTest {

  private static final Instant T = Instant.parse("2026-12-30T14:12:32Z");

  private static Acercamiento cruce(int a, int b, Instant tca) {
    return new Acercamiento(a, b, tca, 1, 10, 0, 0, 1, PVCoordinates.ZERO, PVCoordinates.ZERO);
  }

  @Test
  void unCruceNuevoSeLlamaPorSusObjetosYSuInstante() {
    var c = cruce(60506, 53994, T);
    assertThat(Enlazador.enlazar(List.of(c), List.of())).containsEntry(c, "60506-53994-20261230T141232");
  }

  @Test
  void conservaElNombreAunqueCambieElInstante() {
    var c = cruce(60506, 53994, T.plusSeconds(95));
    var ayer = new Conocida("60506-53994-20261230T141232", 60506, 53994, T);
    assertThat(Enlazador.enlazar(List.of(c), List.of(ayer))).containsEntry(c, ayer.alerta());
  }

  @Test
  void mediaVueltaDespuesEsOtroCruce() {
    var primero = cruce(1, 2, T);
    var segundo = cruce(1, 2, T.plusSeconds(45 * 60));
    var ayer = new Conocida("1-2-a", 1, 2, T.plusSeconds(20));
    var hoy = Enlazador.enlazar(List.of(primero, segundo), List.of(ayer));
    assertThat(hoy).containsEntry(primero, "1-2-a").containsEntry(segundo, "1-2-20261230T145732");
  }

  @Test
  void cadaAlertaSeUsaUnaSolaVezYGanaLaMasCercana() {
    var lejos = cruce(1, 2, T.plusSeconds(300));
    var cerca = cruce(1, 2, T.plusSeconds(3));
    var hoy = Enlazador.enlazar(List.of(lejos, cerca), List.of(new Conocida("x", 1, 2, T)));
    assertThat(hoy.get(cerca)).isEqualTo("x");
    assertThat(hoy.get(lejos)).isEqualTo("1-2-20261230T141732");
  }

  @Test
  void elOrdenDeLosObjetosNoImporta() {
    var c = cruce(2, 1, T);
    assertThat(Enlazador.enlazar(List.of(c), List.of(new Conocida("x", 1, 2, T)))).containsEntry(c, "x");
  }
}
