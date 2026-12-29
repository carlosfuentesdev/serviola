package io.github.carlosfuentesdev.serviola.proceso;

import java.time.Instant;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

/** El orden de los pasos. Spring Batch apunta cuáles han terminado, y una pasada cortada sigue por el primero que falte. */
@Configuration(proxyBeanMethods = false)
class Pasada {

  static final String NOMBRE = "pasada";

  /** Código de salida cuando el corte es a propósito. */
  static final int CORTADA = 9;

  private interface Trabajo {
    void hacer(Instant pasada) throws Exception;
  }

  private final JobRepository repositorio;
  private final PlatformTransactionManager transacciones;
  private final Ajustes ajustes;

  Pasada(JobRepository repositorio, PlatformTransactionManager transacciones, Ajustes ajustes) {
    this.repositorio = repositorio;
    this.transacciones = transacciones;
    this.ajustes = ajustes;
  }

  @Bean
  Job pasadaCompleta(Pasos pasos) {
    return new JobBuilder(NOMBRE, repositorio)
        // La historia siempre sale del registro, también al seguir una pasada cortada.
        .start(paso("cargar", pasos::cargar, true))
        .next(paso("descargar", pasos::descargar, false))
        .next(paso("comprobar", pasos::comprobar, false))
        .next(paso("cribar", pasos::cribar, false))
        .next(paso("examinar", pasos::examinar, false))
        .next(paso("publicar", pasos::publicar, false))
        .build();
  }

  private Step paso(String nombre, Trabajo trabajo, boolean siempre) {
    return new StepBuilder(nombre, repositorio)
        .tasklet(
            (contribucion, contexto) -> {
              if (nombre.equals(ajustes.cortarEn())) {
                LoggerFactory.getLogger(Pasada.class).warn("Corte a propósito en «{}»", nombre);
                Runtime.getRuntime().halt(CORTADA);
              }
              var parametros = contexto.getStepContext().getJobParameters();
              trabajo.hacer(Almacen.instante(parametros.get(NOMBRE).toString()));
              return RepeatStatus.FINISHED;
            },
            transacciones)
        .allowStartIfComplete(siempre)
        .build();
  }
}
