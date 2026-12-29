package io.github.carlosfuentesdev.serviola.proceso;

import java.io.IOException;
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

/** Decide si toca empezar una pasada o seguir la anterior. */
@Component
class Lanzador implements ApplicationRunner, ExitCodeGenerator {

  private static final Logger LOG = LoggerFactory.getLogger(Lanzador.class);

  /** CelesTrak renueva sus datos cada dos horas y bloquea a quien los pide antes. */
  private static final Duration ENTRE_DESCARGAS = Duration.ofHours(2);

  private final JobOperator operador;
  private final JobRepository repositorio;
  private final Job pasada;
  private final Almacen almacen;
  private final Ajustes ajustes;
  private int codigo;

  Lanzador(JobOperator operador, JobRepository repositorio, Job pasada, Almacen almacen, Ajustes ajustes) {
    this.operador = operador;
    this.repositorio = repositorio;
    this.pasada = pasada;
    this.almacen = almacen;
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
    if (ejecucion.getStatus() != BatchStatus.COMPLETED) {
      codigo = 1;
      if (ejecucion.getAllFailureExceptions().stream().anyMatch(DatosInvalidos.class::isInstance)) {
        // Repetirla daría lo mismo. La próxima vez se empieza de cero.
        operador.abandon(ejecucion);
        almacen.apartar(instante(ejecucion));
      }
    }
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
