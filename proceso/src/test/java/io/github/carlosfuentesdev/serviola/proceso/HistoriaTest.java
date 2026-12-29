package io.github.carlosfuentesdev.serviola.proceso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

class HistoriaTest {

  private static final String CABECERA =
      "pasada,alerta,principal,otro,tca,distancia_km,radial_km,transversal_km,normal_km,velocidad_kms,edad_principal_dias,edad_otro_dias,"
          + "radio_m,x_km,y_km,cxx_km2,cxy_km2,cyy_km2,probabilidad,peor_caso,propuesta,motivos,metodo";
  private static final Instant TCA = Instant.parse("2026-12-30T12:00:00Z");
  private static final PostgreSQLContainer BASE = new PostgreSQLContainer(PasadaTest.IMAGEN);
  private static JdbcClient sql;
  private static Historia historia;

  @BeforeAll
  static void arrancar() {
    BASE.start();
    var datos = new PGSimpleDataSource();
    datos.setUrl(BASE.getJdbcUrl());
    datos.setUser(BASE.getUsername());
    datos.setPassword(BASE.getPassword());
    Flyway.configure().dataSource(datos).load().migrate();
    sql = JdbcClient.create(datos);
    historia = new Historia(sql, new JdbcTemplate(datos), datos);
  }

  @AfterAll
  static void parar() {
    BASE.stop();
  }

  @BeforeEach
  void vaciar() {
    historia.vaciar();
  }

  private static void dicho(int horasAntes, double distancia, String propuesta) throws Exception {
    var pasada = TCA.minus(Duration.ofHours(horasAntes));
    historia.cargarPasada(pasada, "{\"cribado\":{\"objetos\":" + horasAntes + "}}");
    var fila =
        String.format(
            Locale.ROOT, "%s,1-2-x,1,2,%s,%s,0,0,0,10,1,1,10,0,0,1,0,1,1e-07,,%s,CRUCE_LENTO,umbrales-1%n", pasada, TCA, distancia, propuesta);
    historia.cargarPredicciones(CABECERA, new StringReader(CABECERA + "\n" + fila));
  }

  @Test
  void compararLoDichoConLaUltimaEstimacion() throws Exception {
    dicho(50, 3, "DESCARTAR");
    dicho(26, 2, "VIGILAR");
    dicho(2, 0.5, "VIGILAR");
    historia.reconstruirVersiones();

    assertThat(historia.aciertos(TCA.minusSeconds(1))).isEmpty();
    assertThat(historia.aciertos(TCA.plusSeconds(1)))
        .containsExactly(new Historia.Acierto(24, 1, 1, 1.5, 1, 1, 0), new Historia.Acierto(48, 1, 1, 2.5, 1, 0, 1));
    assertThat(historia.objetosDeLaAnterior()).isEqualTo(2);
    assertThat(historia.registro()).isEqualTo(new Historia.Registro(3, TCA.minus(Duration.ofHours(50)), 3));
    assertThat(historia.conocidas(TCA)).singleElement().satisfies(c -> assertThat(c.tca()).isEqualTo(TCA));
  }

  @Test
  void unaAlertaQueNoEstabaEnLaListaNoCuentaComoAnunciada() throws Exception {
    historia.cargarPasada(TCA.minus(Duration.ofHours(30)), "{}");
    dicho(2, 0.5, "VIGILAR");
    historia.reconstruirVersiones();
    assertThat(historia.aciertos(TCA.plusSeconds(1))).containsExactly(new Historia.Acierto(24, 1, 0, null, 1, 0, 0));
  }

  @Test
  void noCabenDosVersionesALaVez() throws Exception {
    dicho(26, 2, "VIGILAR");
    dicho(2, 0.5, "VIGILAR");
    historia.reconstruirVersiones();
    var orden =
        sql.sql("insert into version select alerta, tstzrange(lower(vigencia) + interval '1 hour', null), pasada from version limit 1");
    assertThatThrownBy(orden::update).isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("version_pkey");
  }

  @Test
  void unaCabeceraRaraNoLlegaALaBase() {
    assertThatThrownBy(() -> historia.cargarPredicciones("alerta) from program 'ls' --", new StringReader("")))
        .isInstanceOf(IOException.class);
  }
}
