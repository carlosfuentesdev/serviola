package io.github.carlosfuentesdev.serviola.proceso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** La pasada entera, en un proceso aparte que se puede matar de verdad. */
class PasadaTest {

  static final DockerImageName IMAGEN =
      DockerImageName.parse("postgres:18-alpine@sha256:8b91ad9fee480dd9c050dd82285299bd6922db2a7cf19afb00fdb936ec561ce5")
          .asCompatibleSubstituteFor("postgres");

  @TempDir Path carpeta;
  private PostgreSQLContainer base;
  private CelestrakDeMentira celestrak;

  @BeforeEach
  void preparar() throws IOException {
    base = new PostgreSQLContainer(IMAGEN);
    base.start();
    celestrak = new CelestrakDeMentira();
    var cielo = new CieloDePrueba(Instant.now().minus(Duration.ofHours(3)));
    celestrak.contenido.put(Fuente.ACTIVOS, cielo.activos);
    celestrak.contenido.put(Fuente.RESTOS, cielo.restos);
    celestrak.contenido.put(Fuente.COHETES, cielo.cohetes);
    celestrak.contenido.put(Fuente.SATCAT, cielo.satcat);
    celestrak.contenido.put(Fuente.SOCRATES, cielo.socrates(carpeta));
    celestrak.gcat = CieloDePrueba.GCAT;
  }

  @AfterEach
  void recoger() {
    celestrak.close();
    base.stop();
  }

  @Test
  void unaPasadaCortadaDosVecesSigueSinVolverADescargar() throws Exception {
    assertThat(lanzar("cribar")).isEqualTo(Pasada.CORTADA);
    assertThat(celestrak.peticiones).hasSize(5).allMatch(p -> p.startsWith("conjunction-research/0.1 "));
    assertThat(carpeta.resolve("datos/web/bandeja.json")).doesNotExist();

    assertThat(lanzar("publicar")).isEqualTo(Pasada.CORTADA);
    assertThat(lanzar("")).isZero();

    assertThat(celestrak.peticiones).hasSize(5);
    assertThat(celestrak.peticionesGcat).containsExactly("");
    assertThat(veces("descargar")).isEqualTo(1);
    assertThat(veces("cribar")).isEqualTo(2);
    assertThat(veces("cargar")).isEqualTo(3);
    assertThat(consultar("select count(*) from batch_job_instance")).isEqualTo(1);
    comprobarLoPublicado();
  }

  private void comprobarLoPublicado() throws IOException {
    var bandeja = leer("datos/web/bandeja.json");
    var descartadas = leer("datos/web/descartadas.json");
    int alertas = bandeja.get("alertas").size() + descartadas.size();
    assertThat(alertas).isPositive();
    assertThat(bandeja.at("/cribado/objetos").asInt()).isEqualTo(5);
    assertThat(bandeja.at("/fuentes").size()).isEqualTo(6);
    assertThat(bandeja.at("/metodo").asString()).isEqualTo("umbrales-3");
    for (JsonNode a : List.of(bandeja.get("alertas"), descartadas).stream().flatMap(JsonNode::valueStream).toList()) {
      assertThat(a.at("/principal/tamano").asString()).isEqualTo("CATALOGO");
      assertThat(a.at("/principal/radioM").asDouble() + a.at("/otro/radioM").asDouble()).isCloseTo(a.get("radioM").asDouble(), within(1e-3));
      assertThat(a.get("cerca").isNull()).isEqualTo(a.get("probabilidad").isNull());
      assertThat(a.get("cerca").asDouble(0)).isBetween(0.0, 1.0);
    }
    assertThat(bandeja.at("/registro/pasadas").asInt()).isZero();
    var globo = leer("datos/web/globo.json");
    for (JsonNode a : bandeja.get("alertas")) {
      // Las que la web enseña como urgentes llevan enlace al globo, así que tienen que estar.
      var motivos = a.get("motivos").valueStream().map(JsonNode::asString).toList();
      boolean urgente =
          a.get("propuesta").asString().equals("MANIOBRA")
              || !motivos.contains("CRUCE_LENTO")
                  && (!motivos.contains("DATOS_IMPRECISOS") || motivos.contains("PROBABILIDAD_MEDIA") || motivos.contains("PEOR_CASO_ALTO"));
      assertThat(globo.has(a.get("id").asString())).as("%s", a.get("id")).isEqualTo(urgente);
    }
    assertThat(bandeja.at("/maniobras").size()).isEqualTo(Math.min(3, bandeja.at("/propuestas/MANIOBRA").asInt(0)));
    for (JsonNode tramo : bandeja.at("/examen/tramos")) {
      assertThat(tramo.get("deSocrates").asInt()).isPositive();
      assertThat(tramo.get("deSocratesComparables").asInt()).isEqualTo(tramo.get("deSocrates").asInt());
      assertThat(tramo.get("encontrados").asInt()).isEqualTo(tramo.get("deSocrates").asInt());
      assertThat(tramo.get("deMas").asInt()).isZero();
    }
    var csv = unico("bitacora/predicciones", ".csv");
    assertThat(Files.readAllLines(csv)).hasSize(alertas + 1);
    assertThat(unico("bitacora/pasadas", ".json").getFileName().toString().replace(".json", ".csv")).isEqualTo(csv.getFileName().toString());
  }

  @Test
  void laPasadaSiguienteReconoceLasAlertasDeLaAnterior() throws Exception {
    assertThat(lanzar("")).isZero();
    int primeras = Files.readAllLines(unico("bitacora/predicciones", ".csv")).size() - 1;

    // Con datos de hace un momento no se descarga nada ni se inventa otra pasada.
    assertThat(lanzar("")).isZero();
    assertThat(celestrak.peticiones).hasSize(5);

    // Otra máquina, horas después: la base está vacía y la historia viene del registro.
    base.stop();
    base.start();
    try (var viejas = Files.list(carpeta.resolve("datos/crudo"))) {
      for (Path vieja : viejas.toList()) {
        Files.move(vieja, vieja.resolveSibling("20200101T000000Z"));
      }
    }
    assertThat(lanzar("")).isZero();
    var bandeja = leer("datos/web/bandeja.json");
    assertThat(bandeja.at("/registro/pasadas").asInt()).isEqualTo(1);
    assertThat(bandeja.at("/registro/predicciones").asInt()).isEqualTo(primeras);
    var todas = new ArrayList<JsonNode>();
    bandeja.get("alertas").forEach(todas::add);
    leer("datos/web/descartadas.json").forEach(todas::add);
    assertThat(todas).filteredOn(a -> !a.get("desde").isNull()).hasSizeGreaterThan(todas.size() * 9 / 10);
    assertThat(carpeta.resolve("datos/crudo/20200101T000000Z")).doesNotExist();
  }

  @Test
  void anteUna403NoInsisteYLaSiguienteSoloPideLoQueFalta() throws Exception {
    celestrak.respuesta.put(Fuente.COHETES, 403);
    assertThat(lanzar("")).isEqualTo(Lanzador.SIN_DATOS);
    assertThat(celestrak.peticiones).hasSize(3);
    assertThat(leer("datos/web/intento.json").get("motivo").asString()).contains("403");
    assertThat(Files.readString(unico("bitacora/fallos", ".json"))).contains("403");

    celestrak.respuesta.clear();
    assertThat(lanzar("")).isZero();
    assertThat(celestrak.peticiones).hasSize(6);
    assertThat(leer("datos/web/intento.json").get("motivo").isNull()).isTrue();
  }

  @Test
  void sinSocratesSePublicaIgual() throws Exception {
    celestrak.respuesta.put(Fuente.SOCRATES, 500);
    assertThat(lanzar("")).isZero();
    assertThat(leer("datos/web/bandeja.json").get("examen").isNull()).isTrue();
  }

  @Test
  void unosDatosRarosSeApartanYNoSeRetoman() throws Exception {
    celestrak.contenido.put(Fuente.RESTOS, "<html>Mantenimiento</html>");
    assertThat(lanzar("")).isEqualTo(Lanzador.SIN_DATOS);
    assertThat(carpeta.resolve("datos/cuarentena/restos.csv.gz")).exists();
    assertThat(carpeta.resolve("bitacora/pasadas")).doesNotExist();
    unico("bitacora/fallos", ".json");
    assertThat(consultar("select count(*) from batch_job_execution where status = 'ABANDONED'")).isEqualTo(1);
  }

  private int lanzar(String cortarEn) throws IOException, InterruptedException {
    var orden =
        new ArrayList<>(
            List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp",
                System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                Proceso.class.getName(),
                "--spring.datasource.url=" + base.getJdbcUrl(),
                "--spring.datasource.username=" + base.getUsername(),
                "--spring.datasource.password=" + base.getPassword(),
                "--serviola.celestrak=" + celestrak.direccion(),
                "--serviola.gcat=" + celestrak.direccion() + "/gcat.tsv",
                "--serviola.datos=" + carpeta.resolve("datos"),
                "--serviola.bitacora=" + carpeta.resolve("bitacora"),
                "--serviola.minimo-objetos=5"));
    if (!cortarEn.isEmpty()) {
      orden.add("--serviola.cortar-en=" + cortarEn);
    }
    var salida = carpeta.resolve("salida.txt").toFile();
    var proceso = new ProcessBuilder(orden).redirectErrorStream(true).redirectOutput(salida).start();
    assertThat(proceso.waitFor(3, TimeUnit.MINUTES)).isTrue();
    System.out.println(Files.readString(salida.toPath()));
    return proceso.exitValue();
  }

  private JsonNode leer(String fichero) {
    return JsonMapper.shared().readTree(carpeta.resolve(fichero));
  }

  private Path unico(String donde, String extension) throws IOException {
    try (var todos = Files.walk(carpeta.resolve(donde))) {
      var encontrados = todos.filter(f -> f.toString().endsWith(extension)).toList();
      assertThat(encontrados).hasSize(1);
      return encontrados.getFirst();
    }
  }

  private int veces(String paso) throws SQLException {
    return consultar("select count(*) from batch_step_execution where step_name = '" + paso + "'");
  }

  private int consultar(String sql) throws SQLException {
    try (var conexion = DriverManager.getConnection(base.getJdbcUrl(), base.getUsername(), base.getPassword());
        var orden = conexion.createStatement();
        var filas = orden.executeQuery(sql)) {
      filas.next();
      return filas.getInt(1);
    }
  }
}
