package io.github.carlosfuentesdev.serviola.nucleo.cribado;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;
import org.hipparchus.analysis.UnivariateFunction;
import org.hipparchus.analysis.solvers.BracketingNthOrderBrentSolver;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.PVCoordinates;

/**
 * Busca los acercamientos de unos satélites con todo un catálogo.
 *
 * <ol>
 *   <li>Descarta las parejas cuyas órbitas nunca coinciden en altura, ni al principio ni durante la ventana.
 *   <li>Calcula posiciones cada minuto y busca los pasos en que dos objetos dejan de acercarse y empiezan a alejarse.
 *   <li>Estima lo cerca que han llegado a estar y, si es poco, ajusta el instante exacto.
 * </ol>
 */
public final class Cribador {

  private static final int LOTE = 64;

  /** Radio, en kilómetros, a partir del cual ya no hay aire que frene: lo que pasa siempre por encima no cae en una semana. */
  private static final double SIN_AIRE_KM = 6378 + 1000;

  /**
   * Ajustes del cribado.
   *
   * @param umbralKm distancia por debajo de la cual hay acercamiento
   * @param margenAlturaKm holgura al comparar alturas, porque las órbitas públicas son aproximadas
   * @param margenBusquedaKm distancia estimada a partir de la cual no merece la pena ajustar
   */
  public record Ajustes(double pasoSegundos, double umbralKm, double margenAlturaKm, double margenBusquedaKm) {
    public static final Ajustes HABITUALES = new Ajustes(60, 5, 25, 15);

    public Ajustes {
      if (!(pasoSegundos > 0 && umbralKm > 0 && margenAlturaKm >= 0 && margenBusquedaKm >= umbralKm)) {
        throw new IllegalArgumentException("Ajustes de cribado sin sentido");
      }
    }
  }

  /**
   * Lo encontrado y lo que ha costado.
   *
   * @param candidatos objetos que coinciden en altura con algún satélite vigilado
   * @param incompletos objetos cuya órbita no se ha podido calcular hasta el final de la ventana
   */
  public record Resultado(
      List<Acercamiento> acercamientos,
      int vigilados,
      int candidatos,
      long parejas,
      long posiciones,
      Set<Integer> incompletos,
      Duration tiempo) {}

  private final Ajustes ajustes;

  public Cribador(Ajustes ajustes) {
    this.ajustes = ajustes;
  }

  public Resultado cribar(
      Collection<Integer> vigilados, Map<Integer, Elementos> catalogo, Instant inicio, Duration ventana) {
    long reloj = System.nanoTime();
    List<Elementos> principales = vigilados.stream().sorted().map(catalogo::get).filter(e -> e != null).toList();
    Set<Integer> esPrincipal = Set.copyOf(principales.stream().map(Elementos::norad).toList());
    AbsoluteDate cero = Tiempo.fecha(inicio);
    int pasos = (int) Math.ceil(ventana.toMillis() / 1000.0 / ajustes.pasoSegundos()) + 1;
    var fechas = new AbsoluteDate[pasos];
    for (int k = 0; k < pasos; k++) {
      fechas[k] = cero.shiftedBy(k * ajustes.pasoSegundos());
    }
    List<Muestra> muestras = principales.parallelStream().map(p -> Muestra.de(p, cero, fechas)).toList();
    double masBajo = muestras.stream().mapToDouble(m -> m.alturas().minimoKm()).min().orElse(Double.POSITIVE_INFINITY);
    List<Elementos> candidatos =
        catalogo.values().stream()
            .filter(o -> puedeCaerHasta(masBajo, o) || principales.stream().anyMatch(p -> coincidenEnAltura(p, o)))
            .sorted(Comparator.comparingInt(Elementos::norad))
            .toList();

    List<Parcial> parciales =
        IntStream.range(0, (candidatos.size() + LOTE - 1) / LOTE)
            .parallel()
            .mapToObj(
                i -> {
                  var lote = candidatos.subList(i * LOTE, Math.min((i + 1) * LOTE, candidatos.size()));
                  return new Tarea(inicio, cero, fechas, muestras, esPrincipal).cribar(lote);
                })
            .toList();

    var acercamientos = new ArrayList<Acercamiento>();
    var incompletos = new TreeSet<Integer>();
    long parejas = 0;
    for (Parcial p : parciales) {
      acercamientos.addAll(p.acercamientos());
      incompletos.addAll(p.incompletos());
      parejas += p.parejas();
    }
    acercamientos.sort(Comparator.comparing(Acercamiento::tca).thenComparingInt(Acercamiento::otro));
    return new Resultado(
        List.copyOf(acercamientos),
        principales.size(),
        candidatos.size(),
        parejas,
        (long) pasos * (principales.size() + candidatos.size()),
        incompletos,
        Duration.ofNanos(System.nanoTime() - reloj));
  }

  private boolean coincidenEnAltura(Elementos a, Elementos b) {
    double margen = ajustes.margenAlturaKm();
    return a.radioPerigeoKm() <= b.radioApogeoKm() + margen && b.radioPerigeoKm() <= a.radioApogeoKm() + margen;
  }

  private boolean puedeCaerHasta(double radioKm, Elementos o) {
    return o.radioPerigeoKm() < SIN_AIRE_KM && o.radioApogeoKm() + ajustes.margenAlturaKm() >= radioKm;
  }

  /** Distancias al centro de la Tierra entre las que se mueve un objeto durante la ventana. Un satélite que cae puede bajar decenas de kilómetros. */
  private record Alturas(double minimoKm, double maximoKm) {
    static Alturas de(double[] estados, int validos) {
      double minimo2 = Double.POSITIVE_INFINITY;
      double maximo2 = Double.NEGATIVE_INFINITY;
      for (int i = 0; i < 6 * validos; i += 6) {
        double r2 = estados[i] * estados[i] + estados[i + 1] * estados[i + 1] + estados[i + 2] * estados[i + 2];
        minimo2 = Math.min(minimo2, r2);
        maximo2 = Math.max(maximo2, r2);
      }
      return validos == 0 ? new Alturas(minimo2, maximo2) : new Alturas(Math.sqrt(minimo2) / 1000, Math.sqrt(maximo2) / 1000);
    }

    boolean coinciden(Alturas otra, double margenKm) {
      return minimoKm <= otra.maximoKm + margenKm && otra.minimoKm <= maximoKm + margenKm;
    }
  }

  private record Muestra(Elementos elementos, double[] estados, int validos, Alturas alturas) {
    static Muestra de(Elementos elementos, AbsoluteDate cero, AbsoluteDate[] fechas) {
      var estados = new double[6 * fechas.length];
      int validos = new Trayectoria(elementos, cero).muestrear(fechas, estados);
      return new Muestra(elementos, estados, validos, Alturas.de(estados, validos));
    }
  }

  private record Parcial(List<Acercamiento> acercamientos, List<Integer> incompletos, long parejas) {}

  /** Criba un lote de candidatos en un solo hilo, con sus propios propagadores. */
  private final class Tarea {
    private final Instant inicio;
    private final AbsoluteDate cero;
    private final AbsoluteDate[] fechas;
    private final List<Muestra> principales;
    private final Set<Integer> esPrincipal;
    private final Trayectoria[] trayectorias;
    private final BracketingNthOrderBrentSolver ajuste = new BracketingNthOrderBrentSolver(1e-14, 1e-7, 5);
    private final List<Acercamiento> encontrados = new ArrayList<>();

    Tarea(
        Instant inicio, AbsoluteDate cero, AbsoluteDate[] fechas, List<Muestra> principales, Set<Integer> esPrincipal) {
      this.inicio = inicio;
      this.cero = cero;
      this.fechas = fechas;
      this.principales = principales;
      this.esPrincipal = esPrincipal;
      this.trayectorias = new Trayectoria[principales.size()];
    }

    Parcial cribar(List<Elementos> lote) {
      var estados = new double[6 * fechas.length];
      var incompletos = new ArrayList<Integer>();
      long parejas = 0;
      for (Elementos candidato : lote) {
        var trayectoria = new Trayectoria(candidato, cero);
        int validos = trayectoria.muestrear(fechas, estados);
        if (validos < fechas.length) {
          incompletos.add(candidato.norad());
        }
        var alturas = Alturas.de(estados, validos);
        for (int j = 0; j < principales.size(); j++) {
          Muestra principal = principales.get(j);
          if (repetida(principal.elementos(), candidato)
              || !(coincidenEnAltura(principal.elementos(), candidato)
                  || principal.alturas().coinciden(alturas, ajustes.margenAlturaKm()))) {
            continue;
          }
          parejas++;
          buscar(j, candidato, trayectoria, estados, Math.min(validos, principal.validos()));
        }
      }
      return new Parcial(encontrados, incompletos, parejas);
    }

    /** Un objeto consigo mismo, o dos vigilados que ya se han mirado en el otro orden. */
    private boolean repetida(Elementos principal, Elementos candidato) {
      return principal.norad() == candidato.norad()
          || (esPrincipal.contains(candidato.norad()) && candidato.norad() < principal.norad());
    }

    private void buscar(int j, Elementos candidato, Trayectoria otra, double[] b, int validos) {
      double[] a = principales.get(j).estados();
      double paso = ajustes.pasoSegundos();
      double limite = ajustes.margenBusquedaKm() * 1000;
      double limite2 = limite * limite;
      double antesAcerca = Double.NaN;
      double antesMinimo2 = Double.NaN;
      for (int k = 0; k < validos; k++) {
        int i = 6 * k;
        double x = b[i] - a[i];
        double y = b[i + 1] - a[i + 1];
        double z = b[i + 2] - a[i + 2];
        double vx = b[i + 3] - a[i + 3];
        double vy = b[i + 4] - a[i + 4];
        double vz = b[i + 5] - a[i + 5];
        // Negativo: se acercan. Positivo: se alejan.
        double acerca = x * vx + y * vy + z * vz;
        // Lo más cerca que pasarían en línea recta, al cuadrado.
        double minimo2 = x * x + y * y + z * z - acerca * acerca / Math.max(vx * vx + vy * vy + vz * vz, 1e-9);
        if (antesAcerca <= 0 && acerca > 0 && Math.min(antesMinimo2, minimo2) < limite2) {
          ajustar(j, candidato, otra, (k - 1) * paso, k * paso);
        }
        antesAcerca = acerca;
        antesMinimo2 = minimo2;
      }
    }

    private void ajustar(int j, Elementos candidato, Trayectoria otra, double desde, double hasta) {
      Elementos principal = principales.get(j).elementos();
      if (trayectorias[j] == null) {
        trayectorias[j] = new Trayectoria(principal, cero);
      }
      Trayectoria una = trayectorias[j];
      UnivariateFunction ritmo = s -> seAcercan(una.en(s), otra.en(s));
      // En órbitas altas SGP4 integra por pasos y puede variar un pelo según por dónde se llegue: se abre el intervalo.
      double holgura = ritmo.value(desde) <= 0 && ritmo.value(hasta) >= 0 ? 0 : 1;
      double t = ajuste.solve(100, ritmo, desde - holgura, hasta + holgura);
      var cruce =
          Acercamiento.de(principal.norad(), candidato.norad(), Tiempo.mas(inicio, t), una.en(t), otra.en(t));
      if (cruce.distanciaKm() < ajustes.umbralKm()) {
        encontrados.add(cruce);
      }
    }

    private static double seAcercan(PVCoordinates a, PVCoordinates b) {
      return b.getPosition()
          .subtract(a.getPosition())
          .dotProduct(b.getVelocity().subtract(a.getVelocity()));
    }
  }
}
