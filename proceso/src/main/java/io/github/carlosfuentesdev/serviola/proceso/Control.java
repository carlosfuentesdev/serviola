package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.LectorElementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Comprueba que lo descargado tiene sentido antes de calcular nada con ello. */
final class Control {

  private static final double RECHAZOS_MAXIMOS = 0.01;
  private static final double CAMBIO_MAXIMO = 0.1;
  private static final double VIGILADOS_MINIMOS = 0.8;
  private static final double DIAS_MAXIMOS = 3;

  private Control() {}

  /**
   * Razones para no fiarse. Vacía si todo está bien.
   *
   * @param anterior objetos que había en la pasada anterior; nulo si no la hay
   */
  static List<String> problemas(
      LectorElementos.Lectura lectura, Satcat satcat, Instant ahora, int minimo, Integer anterior) {
    var problemas = new ArrayList<String>();
    int objetos = lectura.elementos().size();
    int rechazos = lectura.rechazos().size();
    if (objetos < minimo) {
      problemas.add("Solo hay %d objetos y se esperaban al menos %d".formatted(objetos, minimo));
    }
    if (rechazos > RECHAZOS_MAXIMOS * (objetos + rechazos)) {
      problemas.add("Se han apartado %d filas; la primera, por: %s".formatted(rechazos, lectura.rechazos().getFirst().motivo()));
    }
    if (anterior != null && Math.abs(objetos - anterior) > CAMBIO_MAXIMO * anterior) {
      problemas.add("Había %d objetos y ahora hay %d".formatted(anterior, objetos));
    }
    var vigilados = satcat.activosDe("SPN");
    long conDatos = vigilados.stream().filter(lectura.elementos()::containsKey).count();
    if (vigilados.isEmpty() || conDatos < VIGILADOS_MINIMOS * vigilados.size()) {
      problemas.add("Solo %d de los %d satélites vigilados tienen datos".formatted(conDatos, vigilados.size()));
    }
    if (objetos > 0) {
      var edades = lectura.elementos().values().stream().mapToDouble(e -> e.antiguedadDias(ahora)).sorted().toArray();
      if (edades[edades.length / 2] > DIAS_MAXIMOS) {
        problemas.add("La mitad de los datos tiene más de %.1f días".formatted(edades[edades.length / 2]));
      }
    }
    return problemas;
  }
}
