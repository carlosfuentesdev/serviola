package io.github.carlosfuentesdev.serviola.nucleo.referencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import java.io.IOException;
import java.io.StringReader;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.orekit.utils.PVCoordinates;

class ContrasteTest {

  private static final Instant INICIO = Instant.parse("2026-12-29T02:00:00Z");
  private static final Instant FIN = Instant.parse("2026-12-30T02:00:00Z");
  private static final Instant EPOCA = Instant.parse("2026-12-28T12:00:00Z");

  /** SOCRATES partió de otros datos para el objeto 4, y el cruce 1 × 5 es de otro día. */
  private static final String SOCRATES =
      """
      NORAD_CAT_ID_1,OBJECT_NAME_1,DSE_1,NORAD_CAT_ID_2,OBJECT_NAME_2,DSE_2,TCA,TCA_RANGE,TCA_RELATIVE_SPEED,MAX_PROB,DILUTION
      1,UNO [+],1.000,2,DOS [+],1.000,2026-12-29 12:00:00.000,1.000,10.0,1.0E-05,0.2
      3,TRES [-],1.250,1,UNO [+],1.250,2026-12-29 18:00:00.000,2.000,10.0,1.0E-05,0.2
      1,UNO [+],1.000,4,CUATRO [+],3.000,2026-12-29 12:00:10.000,3.000,10.0,1.0E-05,0.2
      1,UNO [+],3.000,5,CINCO [+],3.000,2026-12-31 12:00:00.000,3.000,10.0,1.0E-05,0.2
      2,DOS [+],1.000,3,TRES [-],1.000,2026-12-29 12:00:00.000,3.000,10.0,1.0E-05,0.2
      """;

  private static final Map<Integer, Elementos> CATALOGO =
      Stream.of(1, 2, 3, 4, 5)
          .collect(Collectors.toMap(
              id -> id, id -> new Elementos(id, "", "", EPOCA, 15, 0, 97, 0, 0, 0, 0, 0, 0, 0, 0)));

  private static Acercamiento propio(int a, int b, String tca, double km) {
    return new Acercamiento(a, b, Instant.parse(tca), km, 10, 0, 0, km, PVCoordinates.ZERO, PVCoordinates.ZERO);
  }

  @Test
  void cuentaLoQueFaltaYLoQueSobraConSusDenominadores() throws IOException {
    var propios =
        List.of(
            propio(1, 2, "2026-12-29T12:00:00.001Z", 1.001),
            propio(1, 5, "2026-12-29T20:00:00Z", 4),
            propio(1, 4, "2026-12-29T21:00:00Z", 4));

    var c = Contraste.entre(Socrates.leer(new StringReader(SOCRATES)), propios, CATALOGO, List.of(1), INICIO, FIN);

    assertThat(c.deSocrates()).isEqualTo(3);
    assertThat(c.deSocratesComparables()).isEqualTo(2);
    assertThat(c.encontrados()).isEqualTo(1);
    assertThat(c.escapados()).singleElement().satisfies(f -> assertThat(f.a()).isEqualTo(3));
    assertThat(c.propios()).isEqualTo(3);
    assertThat(c.propiosComparables()).isEqualTo(2);
    assertThat(c.deMas()).singleElement().satisfies(p -> assertThat(p.otro()).isEqualTo(5));
    assertThat(c.distanciaMaximaM()).isCloseTo(1, within(1e-6));
    assertThat(c.instanteMaximoS()).isCloseTo(0.001, within(1e-9));
  }

  @Test
  void elOrdenDeLosDosObjetosDaIgual() throws IOException {
    var propios = List.of(propio(1, 2, "2026-12-29T12:00:00Z", 1), propio(1, 3, "2026-12-29T18:00:00Z", 2));

    var c = Contraste.entre(Socrates.leer(new StringReader(SOCRATES)), propios, CATALOGO, List.of(1), INICIO, FIN);

    assertThat(c.encontrados()).isEqualTo(2);
    assertThat(c.escapados()).isEmpty();
    assertThat(c.deMas()).isEmpty();
  }
}
