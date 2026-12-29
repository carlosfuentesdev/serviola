package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.time.Instant;
import java.util.ArrayList;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Los datos son inventados: el repo no incluye ficheros de CelesTrak. */
class LectorElementosTest {

  private static final Instant AHORA = Instant.parse("2026-12-29T12:00:00Z");
  private static final String CABECERA =
      "OBJECT_NAME,OBJECT_ID,EPOCH,MEAN_MOTION,ECCENTRICITY,INCLINATION,RA_OF_ASC_NODE,ARG_OF_PERICENTER,MEAN_ANOMALY,"
          + "EPHEMERIS_TYPE,CLASSIFICATION_TYPE,NORAD_CAT_ID,ELEMENT_SET_NO,REV_AT_EPOCH,BSTAR,MEAN_MOTION_DOT,MEAN_MOTION_DDOT\n";
  private static final String BUENA =
      "PRUEBA 1,2026-001A,2026-12-29T03:55:56.500032,15.1,.001,97.5,10,20,30,0,U,101844,999,12,.4E-4,.1E-5,0\n";

  private static LectorElementos.Lectura leer(String texto) throws IOException {
    var lectura = new LectorElementos.Lectura(new TreeMap<>(), new ArrayList<>());
    LectorElementos.leer("prueba.csv", new StringReader(texto), AHORA, lectura);
    return lectura;
  }

  @Test
  void leeUnObjetoConNumeroDeSeisCifras() throws IOException {
    var lectura = leer(CABECERA + BUENA);

    assertThat(lectura.rechazos()).isEmpty();
    var e = lectura.elementos().get(101_844);
    assertThat(e.nombre()).isEqualTo("PRUEBA 1");
    assertThat(e.epoca()).isEqualTo(Instant.parse("2026-12-29T03:55:56.500032Z"));
    assertThat(e.excentricidad()).isEqualTo(0.001);
    assertThat(e.bstar()).isEqualTo(0.4e-4);
  }

  @Test
  void seQuedaConElDatoMasReciente() throws IOException {
    var vieja = BUENA.replace("2026-12-29T03", "2026-12-28T03").replace("15.1,", "15.2,");

    assertThat(leer(CABECERA + BUENA + vieja).elementos().get(101_844).movimientoMedio()).isEqualTo(15.1);
    assertThat(leer(CABECERA + vieja + BUENA).elementos().get(101_844).movimientoMedio()).isEqualTo(15.1);
  }

  @ParameterizedTest
  @CsvSource({
    "'15.1,.001', '15.1,1.2'",
    "'15.1,.001', 'NaN,.001'",
    "'15.1,.001', ',.001'",
    "'2026-12-29T03:55:56.500032', '2026-09-01T00:00:00'",
    "'2026-12-29T03:55:56.500032', '2027-02-01T00:00:00'",
    "'2026-12-29T03:55:56.500032', 'ayer'",
    "',U,101844', ',U,-4'"
  })
  void apartaLaFilaQueNoSeSostieneYSigue(String original, String estropeada) throws IOException {
    var otra = BUENA.replace("101844", "101845");

    var lectura = leer(CABECERA + BUENA.replace(original, estropeada) + otra);

    assertThat(lectura.elementos()).containsOnlyKeys(101_845);
    assertThat(lectura.rechazos()).singleElement().satisfies(r -> assertThat(r.fila()).isEqualTo(1));
  }

  @Test
  void siCambiaElFormatoNoLeeNada() {
    assertThatThrownBy(() -> leer(CABECERA.replace("MEAN_MOTION,", "MOVIMIENTO,") + BUENA))
        .isInstanceOf(FormatoInesperado.class)
        .hasMessageContaining("MEAN_MOTION");
    assertThatThrownBy(() -> leer("<html><body>Error</body></html>")).isInstanceOf(FormatoInesperado.class);
  }

  @Test
  void delSatcatSalenLosActivosDeUnPais() throws IOException {
    var satcat =
        Satcat.leer(
            new StringReader(
                """
                OBJECT_NAME,OBJECT_ID,NORAD_CAT_ID,OBJECT_TYPE,OPS_STATUS_CODE,OWNER,LAUNCH_DATE,LAUNCH_SITE,DECAY_DATE,PERIOD,INCLINATION,APOGEE,PERIGEE,RCS,DATA_STATUS_CODE,ORBIT_CENTER,ORBIT_TYPE
                UNO,2026-001A,1,PAY,+,SPN,2026-01-01,X,,95,97,500,490,,,EA,ORB
                INACTIVO,2026-001B,2,PAY,-,SPN,2026-01-01,X,,95,97,500,490,1.5,,EA,ORB
                CAIDO,2026-001C,3,PAY,+,SPN,2026-01-01,X,2026-05-01,95,97,500,490,,,EA,IMP
                RESTO,2026-001D,4,DEB,,SPN,2026-01-01,X,,95,97,500,490,,,EA,ORB
                AJENO,2026-001E,100005,PAY,+,FR,2026-01-01,X,,95,97,500,490,,,EA,ORB
                """));

    assertThat(satcat.activosDe("SPN")).containsExactly(1);
    assertThat(satcat.ficha(2).seccionRadar()).isEqualTo(1.5);
    assertThat(satcat.ficha(4).tipo()).isEqualTo(Satcat.Tipo.RESTO);
    assertThat(satcat.ficha(9)).isNull();
  }
}
