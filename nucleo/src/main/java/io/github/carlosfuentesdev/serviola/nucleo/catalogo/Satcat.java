package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.csv.CSVRecord;

/** Catálogo de satélites: de quién es cada objeto, qué es y si sigue activo. */
public final class Satcat {

  private static final List<String> COLUMNAS =
      List.of(
          "OBJECT_NAME", "NORAD_CAT_ID", "OBJECT_TYPE", "OPS_STATUS_CODE", "OWNER", "DECAY_DATE", "RCS", "ORBIT_CENTER");

  /** Operativo, parcialmente operativo, de reserva, en espera o con la misión prorrogada. */
  private static final Set<String> ACTIVO = Set.of("+", "P", "B", "S", "X");

  /** Qué es un objeto. */
  public enum Tipo {
    SATELITE,
    COHETE,
    RESTO,
    DESCONOCIDO;

    static Tipo de(String codigo) {
      return switch (codigo) {
        case "PAY" -> SATELITE;
        case "R/B" -> COHETE;
        case "DEB" -> RESTO;
        default -> DESCONOCIDO;
      };
    }
  }

  /**
   * Ficha de un objeto.
   *
   * @param seccionRadar en metros cuadrados; nula si no se publica
   */
  public record Ficha(
      int norad, String nombre, Tipo tipo, String estado, String propietario, boolean enOrbita, Double seccionRadar) {

    public boolean activo() {
      return enOrbita && tipo == Tipo.SATELITE && ACTIVO.contains(estado);
    }
  }

  private final Map<Integer, Ficha> fichas;

  private Satcat(Map<Integer, Ficha> fichas) {
    this.fichas = fichas;
  }

  public static Satcat leer(Reader texto) throws IOException {
    var fichas = new HashMap<Integer, Ficha>();
    try (var csv = Csv.abrir(texto, COLUMNAS)) {
      for (CSVRecord f : csv) {
        int norad = Integer.parseInt(f.get("NORAD_CAT_ID"));
        boolean enOrbita = f.get("DECAY_DATE").isEmpty() && f.get("ORBIT_CENTER").equals("EA");
        var rcs = f.get("RCS").isEmpty() ? null : Double.valueOf(f.get("RCS"));
        fichas.put(
            norad,
            new Ficha(
                norad,
                f.get("OBJECT_NAME"),
                Tipo.de(f.get("OBJECT_TYPE")),
                f.get("OPS_STATUS_CODE"),
                f.get("OWNER"),
                enOrbita,
                rcs));
      }
    }
    return new Satcat(fichas);
  }

  public Ficha ficha(int norad) {
    return fichas.get(norad);
  }

  public int tamano() {
    return fichas.size();
  }

  /** Números de los objetos cuyo nombre empieza así. */
  public Set<Integer> numerosDe(String serie) {
    return fichas.values().stream().filter(f -> f.nombre().startsWith(serie)).map(Ficha::norad).collect(Collectors.toUnmodifiableSet());
  }

  /** Satélites activos de un propietario, según el código de país del catálogo. */
  public Set<Integer> activosDe(String propietario) {
    return fichas.values().stream()
        .filter(f -> f.activo() && f.propietario().equals(propietario))
        .map(Ficha::norad)
        .collect(Collectors.toUnmodifiableSet());
  }
}
