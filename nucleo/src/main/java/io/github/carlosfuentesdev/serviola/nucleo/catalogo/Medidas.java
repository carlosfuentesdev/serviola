package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dimensiones de los objetos según GCAT, el catálogo de Jonathan McDowell. Va separado por tabuladores y no usa comillas. */
public final class Medidas {

  private static final String NORAD = "Satcat";

  /** Cada dimensión con la columna que dice si es una estimación. */
  private static final Map<String, String> DIMENSIONES = Map.of("Length", "LFlag", "Diameter", "DFlag", "Span", "SpanFlag");

  /** La Estación Espacial Internacional mide 109 m. Lo que pase de esto son cables desplegados, no un cuerpo. */
  private static final double MAXIMO_M = 120;

  /**
   * La mayor dimensión de un objeto.
   *
   * @param estimada el propio catálogo la marca como dudosa
   */
  public record Medida(double mayorM, boolean estimada) {}

  private final Map<Integer, Medida> medidas;

  private Medidas(Map<Integer, Medida> medidas) {
    this.medidas = medidas;
  }

  public static Medidas ninguna() {
    return new Medidas(Map.of());
  }

  public static Medidas leer(Reader texto) throws IOException {
    var lineas = new BufferedReader(texto);
    var cabecera = lineas.readLine();
    var columnas = cabecera == null ? List.<String>of() : Arrays.stream(cabecera.split("\t", -1)).map(String::strip).toList();
    if (!columnas.contains(NORAD) || !DIMENSIONES.entrySet().stream().allMatch(d -> columnas.contains(d.getKey()) && columnas.contains(d.getValue()))) {
      throw new FormatoInesperado("GCAT no trae las columnas esperadas");
    }
    int norad = columnas.indexOf(NORAD);
    var medidas = new HashMap<Integer, Medida>();
    for (String linea = lineas.readLine(); linea != null; linea = lineas.readLine()) {
      var celdas = linea.split("\t", -1);
      // Fuera los comentarios y los objetos sin número de catálogo.
      if (celdas.length != columnas.size() || !celdas[norad].strip().matches("\\d{1,9}")) {
        continue;
      }
      Medida mayor = null;
      for (var dimension : DIMENSIONES.entrySet()) {
        double metros = metros(celdas[columnas.indexOf(dimension.getKey())]);
        if (metros > 0 && metros <= MAXIMO_M && (mayor == null || metros > mayor.mayorM())) {
          mayor = new Medida(metros, celdas[columnas.indexOf(dimension.getValue())].contains("?"));
        }
      }
      if (mayor != null) {
        medidas.put(Integer.valueOf(celdas[norad].strip()), mayor);
      }
    }
    return new Medidas(medidas);
  }

  /** Cero si no hay dato. */
  private static double metros(String celda) {
    return celda.strip().matches("\\d+(\\.\\d+)?") ? Double.parseDouble(celda.strip()) : 0;
  }

  /** Nula si el catálogo no la da. */
  public Medida de(int norad) {
    return medidas.get(norad);
  }

  public int cuantas() {
    return medidas.size();
  }
}
