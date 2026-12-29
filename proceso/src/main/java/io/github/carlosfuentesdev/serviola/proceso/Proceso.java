package io.github.carlosfuentesdev.serviola.proceso;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Arranca una pasada, o sigue la que se quedó a medias, y termina. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class Proceso {

  public static void main(String[] args) {
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    System.exit(SpringApplication.exit(SpringApplication.run(Proceso.class, args)));
  }
}
