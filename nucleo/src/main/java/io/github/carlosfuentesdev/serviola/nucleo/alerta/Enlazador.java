package io.github.carlosfuentesdev.serviola.nucleo.alerta;

import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reconoce hoy las alertas de ayer.
 *
 * <p>Con datos nuevos, el instante del cruce se mueve unos segundos, o minutos si los dos objetos van casi a la par. Dos objetos se vuelven a
 * cruzar cada media vuelta, unos 45 minutos: dentro de diez minutos se trata del mismo cruce.
 */
public final class Enlazador {

  private static final Duration MISMO_CRUCE = Duration.ofMinutes(10);
  private static final DateTimeFormatter SELLO = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss").withZone(ZoneOffset.UTC);

  /** Una alerta ya conocida, con el último instante que se le calculó. */
  public record Conocida(String alerta, int principal, int otro, Instant tca) {}

  private record Candidato(Acercamiento cruce, Conocida conocida, Duration diferencia) {}

  private Enlazador() {}

  /** Da a cada acercamiento el identificador de su alerta: el de ayer si existe, o uno nuevo. */
  public static Map<Acercamiento, String> enlazar(List<Acercamiento> cruces, Collection<Conocida> conocidas) {
    var candidatos = new ArrayList<Candidato>();
    for (Acercamiento cruce : cruces) {
      for (Conocida c : conocidas) {
        if (cruce.mismaPareja(c.principal(), c.otro())) {
          var diferencia = Duration.between(c.tca(), cruce.tca()).abs();
          if (diferencia.compareTo(MISMO_CRUCE) <= 0) {
            candidatos.add(new Candidato(cruce, c, diferencia));
          }
        }
      }
    }
    // Primero las parejas más claras: cada alerta se usa una vez.
    candidatos.sort(Comparator.comparing(Candidato::diferencia));
    var usadas = new HashSet<String>();
    var porCruce = new LinkedHashMap<Acercamiento, String>();
    for (Candidato c : candidatos) {
      if (!porCruce.containsKey(c.cruce()) && usadas.add(c.conocida().alerta())) {
        porCruce.put(c.cruce(), c.conocida().alerta());
      }
    }
    for (Acercamiento cruce : cruces) {
      porCruce.computeIfAbsent(cruce, Enlazador::nueva);
    }
    return porCruce;
  }

  private static String nueva(Acercamiento cruce) {
    return cruce.principal() + "-" + cruce.otro() + "-" + SELLO.format(cruce.tca());
  }
}
