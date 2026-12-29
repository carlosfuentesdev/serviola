package io.github.carlosfuentesdev.serviola.nucleo.medicion;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Csv;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.LectorElementos;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.referencia.Contraste;
import io.github.carlosfuentesdev.serviola.nucleo.referencia.Socrates;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/** Criba los satélites de un país con los ficheros ya descargados y lo compara con SOCRATES. Escribe Markdown. */
public final class MedirCribado {

  private MedirCribado() {}

  public static void main(String[] args) throws IOException {
    Path carpeta = Path.of(args[0]);
    var ventana = Duration.ofDays(Long.parseLong(args[1]));
    Satcat satcat;
    try (var texto = Csv.fichero(carpeta.resolve("satcat.csv"))) {
      satcat = Satcat.leer(texto);
    }
    List<Socrates.Fila> socrates;
    try (var texto = Csv.fichero(carpeta.resolve("socrates.csv"))) {
      socrates = Socrates.leer(texto);
    }
    var ficheros = List.of("activos.csv", "restos.csv", "cohetes.csv").stream().map(carpeta::resolve).toList();
    var lectura = LectorElementos.leer(ficheros, Instant.now());
    var espanoles = satcat.activosDe("SPN");
    Instant inicio =
        socrates.stream().map(Socrates.Fila::tca).min(Instant::compareTo).orElseThrow().truncatedTo(ChronoUnit.HOURS);

    var resultado =
        new Cribador(Cribador.Ajustes.HABITUALES).cribar(espanoles, lectura.elementos(), inicio, ventana);

    escribir("## Cribado de %d días desde %s%n%n", ventana.toDays(), inicio);
    escribir("| Medida | Valor |%n|---|---:|%n");
    escribir("| Objetos con elementos | %,d |%n", lectura.elementos().size());
    escribir("| Filas apartadas | %,d |%n", lectura.rechazos().size());
    escribir("| Satélites españoles activos con elementos | %d de %d |%n", resultado.vigilados(), espanoles.size());
    escribir("| Objetos que coinciden en altura | %,d |%n", resultado.candidatos());
    escribir("| Parejas examinadas | %,d |%n", resultado.parejas());
    escribir("| Posiciones calculadas | %,d |%n", resultado.posiciones());
    escribir("| Objetos con la órbita incompleta | %d |%n", resultado.incompletos().size());
    escribir("| Acercamientos a menos de 5 km | %,d |%n", resultado.acercamientos().size());
    escribir("| Tiempo de cribado | %.1f s con %d núcleos |%n%n",
        resultado.tiempo().toMillis() / 1000.0, Runtime.getRuntime().availableProcessors());

    escribir("## Comparación con SOCRATES%n%n");
    escribir("| Horas | Suyos | Comparables | Encontrados | Propios | Comparables | De más | Dif. mediana (m) | Dif. máxima (m) | Dif. de instante (s) |%n");
    escribir("|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|%n");
    Contraste ultimo = null;
    for (long dias : List.of(1L, 3L, ventana.toDays())) {
      ultimo =
          Contraste.entre(
              socrates, resultado.acercamientos(), lectura.elementos(), espanoles, inicio, inicio.plus(Duration.ofDays(dias)));
      escribir("| %d | %d | %d | %d | %d | %d | %d | %.2f | %.2f | %.4f |%n",
          dias * 24, ultimo.deSocrates(), ultimo.deSocratesComparables(), ultimo.encontrados(), ultimo.propios(),
          ultimo.propiosComparables(), ultimo.deMas().size(), ultimo.distanciaMedianaM(), ultimo.distanciaMaximaM(),
          ultimo.instanteMaximoS());
    }
    escribir("%n");
    ultimo.escapados().stream().limit(20)
        .forEach(f -> escribir("- Se escapa: %d × %d, %s, %.3f km, %.3f km/s%n", f.a(), f.b(), f.tca(), f.distanciaKm(), f.velocidadKms()));
    ultimo.deMas().stream().limit(20)
        .forEach(p -> escribir("- De más: %d × %d, %s, %.3f km, %.3f km/s%n", p.principal(), p.otro(), p.tca(), p.distanciaKm(), p.velocidadKms()));
    lectura.rechazos().stream().limit(5)
        .forEach(r -> escribir("- Fila apartada: %s, %d, %s%n", r.origen(), r.fila(), r.motivo()));
  }

  private static void escribir(String formato, Object... valores) {
    System.out.printf(Locale.forLanguageTag("es-ES"), formato, valores);
  }
}
