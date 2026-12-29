package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.FormatoInesperado;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Medidas;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamano.Origen;
import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class TamanosTest {

  private static final String SATCAT =
      """
      OBJECT_NAME,NORAD_CAT_ID,OBJECT_TYPE,OPS_STATUS_CODE,OWNER,DECAY_DATE,RCS,ORBIT_CENTER
      MEDIDO,1,PAY,+,SPN,,,EA
      DUDOSO,2,PAY,+,SPN,,,EA
      STARLINK-1,3,PAY,+,US,,,EA
      STARLINK-2,4,PAY,+,US,,,EA
      STARLINK-3,100005,PAY,+,US,,,EA
      SIN DATO,6,PAY,+,SPN,,,EA
      RESTO POR RADAR,7,DEB,,US,,0.0314159265,EA
      RESTO,8,DEB,,US,,,EA
      """;

  private static final String GCAT =
      """
      #JCAT\tSatcat\tLength\tLFlag\tDiameter\tDFlag\tSpan\tSpanFlag
      # Updated 2026 Dec 29 1016:15
      S1\t00001\t   2.0 \t \t  1.0 \t \t    8.0 \t\s
      S2\t00002\t   0.3 \t \t  0.1 \t \t    0.9 \t?
      S3\t00003\t   3.0 \t \t  1.0 \t \t    9.0 \t\s
      S4\t00004\t   0.3 \t?\t  4.1 \t \t   29.0 \t?
      S6\t00006\t   0.0 \t \t  0.0 \t \t    0.0 \t\s
      S9\tNNA\t   7.0 \t \t  7.0 \t \t    7.0 \t\s
      """;

  private static Tamanos con(String gcat) throws IOException {
    return new Tamanos(Satcat.leer(new StringReader(SATCAT)), Medidas.leer(new StringReader(gcat)));
  }

  @Test
  void usaLaMayorDimensionYDiceDeDondeSale() throws IOException {
    var t = con(GCAT);
    assertThat(t.de(1)).isEqualTo(new Tamano(4, Origen.CATALOGO));
    assertThat(t.de(2)).isEqualTo(new Tamano(0.45, Origen.ESTIMADO));
    assertThat(t.de(4)).isEqualTo(new Tamano(14.5, Origen.ESTIMADO));
  }

  @Test
  void losStarlinkNuevosTomanElTamanoDelUltimoMedido() throws IOException {
    assertThat(con(GCAT).de(100005)).isEqualTo(new Tamano(14.5, Origen.ESTIMADO));
  }

  @Test
  void sinMedidaUsaElRadarYSiNoLoHabitual() throws IOException {
    var t = con(GCAT);
    assertThat(t.de(6)).isEqualTo(new Tamano(2.5, Origen.SUPUESTO));
    assertThat(t.de(7).origen()).isEqualTo(Origen.RADAR);
    assertThat(t.de(7).radioM()).isCloseTo(0.1, org.assertj.core.data.Offset.offset(1e-6));
    assertThat(t.de(8)).isEqualTo(new Tamano(0.15, Origen.SUPUESTO));
    assertThat(t.de(12345)).isEqualTo(new Tamano(2.5, Origen.SUPUESTO));
  }

  @Test
  void sinGcatTodoSigueTeniendoTamano() throws IOException {
    var t = new Tamanos(Satcat.leer(new StringReader(SATCAT)), Medidas.ninguna());
    assertThat(t.de(100005)).isEqualTo(new Tamano(2.5, Origen.SUPUESTO));
  }

  @Test
  void unaPaginaDeErrorNoSeTomaPorCatalogo() {
    assertThatThrownBy(() -> Medidas.leer(new StringReader("<html>Mantenimiento</html>"))).isInstanceOf(FormatoInesperado.class);
  }
}
