package io.github.carlosfuentesdev.serviola.proceso;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchConstants;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ExitCodeGenerator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Decide si toca empezar una pasada o seguir la anterior. */
@Component
class Lanzador implements ApplicationRunner, ExitCodeGenerator {

  private static final Logger LOG = LoggerFactory.getLogger(Lanzador.class);

  /** CelesTrak renueva sus datos cada dos horas y bloquea a quien los pide antes. */
  private static final Duration ENTRE_DESCARGAS = Duration.ofHours(2);

  /** Código de salida cuando lo que falla son los datos de fuera, no el programa. */
  static final int SIN_DATOS = 3;

  private static final int MOTIVO_MAXIMO = 300;

  /**
   * El último intento, para que la web pueda decir que sus datos son antiguos y por qué.
   *
   * @param motivo por qué no hay datos nuevos; nulo si los hay
   */
  record Intento(Instant momento, String motivo) {}

  private final JobOperator operador;
  private final JobRepository repositorio;
  private final Job pasada;
  private final Almacen almacen;
  private final Bitacora bitacora;
  private final JsonMapper json;
  private final Ajustes ajustes;
  private int codigo;

  Lanzador(
      JobOperator operador,
      JobRepository repositorio,
      Job pasada,
      Almacen almacen,
      Bitacora bitacora,
      JsonMapper json,
      Ajustes ajustes) {
    this.operador = operador;
    this.repositorio = repositorio;
    this.pasada = pasada;
    this.almacen = almacen;
    this.bitacora = bitacora;
    this.json = json;
    this.ajustes = ajustes;
  }

  @Override
  public void run(ApplicationArguments argumentos) throws Exception {
    var ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    var anterior = ultima();
    JobExecution ejecucion;
    if (anterior != null && merecePenaSeguir(anterior, ahora)) {
      LOG.info("Se sigue la pasada {}", instante(anterior));
      ejecucion = seguir(anterior);
    } else if (hayDatosRecientes(ahora)) {
      LOG.info("Los últimos datos tienen menos de dos horas: no se vuelven a pedir");
      return;
    } else {
      ejecucion = operador.start(pasada, new JobParametersBuilder().addString(Pasada.NOMBRE, Almacen.sello(ahora)).toJobParameters());
    }
    if (ejecucion.getStatus() == BatchStatus.COMPLETED) {
      contar(new Intento(ahora, null));
      return;
    }
    codigo = 1;
    for (Throwable fallo : ejecucion.getAllFailureExceptions()) {
      if (fallo instanceof DatosInvalidos) {
        // Repetirla daría lo mismo. La próxima vez se empieza de cero.
        operador.abandon(ejecucion);
        almacen.apartar(instante(ejecucion));
      }
      if (fallo instanceof DatosInvalidos || fallo instanceof FuenteSinRespuesta) {
        codigo = SIN_DATOS;
        var motivo = fallo.getMessage();
        var intento = new Intento(ahora, motivo.substring(0, Math.min(motivo.length(), MOTIVO_MAXIMO)));
        bitacora.anotarFallo(ahora, json.writeValueAsString(intento));
        contar(intento);
        return;
      }
    }
  }

  private void contar(Intento intento) throws IOException {
    json.writeValue(Files.createDirectories(ajustes.datos().resolve("web")).resolve("intento.json"), intento);
  }

  @Override
  public int getExitCode() {
    return codigo;
  }

  private JobExecution ultima() {
    var instancia = repositorio.getLastJobInstance(Pasada.NOMBRE);
    return instancia == null ? null : repositorio.getLastJobExecution(instancia);
  }

  private boolean merecePenaSeguir(JobExecution anterior, Instant ahora) {
    var estado = anterior.getStatus();
    return estado != BatchStatus.COMPLETED
        && estado != BatchStatus.ABANDONED
        && instante(anterior).plus(ajustes.reanudable()).isAfter(ahora);
  }

  private JobExecution seguir(JobExecution anterior) throws Exception {
    if (anterior.isRunning()) {
      // Murió sin poder decirlo: para la base de datos sigue en marcha. La marca de una recuperación anterior se hereda e impediría otra.
      anterior.getExecutionContext().remove(BatchConstants.BATCH_RECOVERED);
      operador.recover(anterior);
    }
    return operador.restart(anterior);
  }

  private boolean hayDatosRecientes(Instant ahora) throws IOException {
    return almacen.fotos().stream().anyMatch(f -> f.plus(ENTRE_DESCARGAS).isAfter(ahora));
  }

  private static Instant instante(JobExecution ejecucion) {
    return Almacen.instante(ejecucion.getJobParameters().getString(Pasada.NOMBRE));
  }
}
