package io.github.carlosfuentesdev.serviola.nucleo.maniobra;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Incertidumbre;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntToDoubleFunction;

/**
 * Busca el impulso más pequeño que quita el peligro sin crear otro.
 *
 * <p>Es una simulación: supone que el satélite puede maniobrar y que lo hace a la perfección.
 */
public final class Planificador {

  /** Lo que se le deja al operador para prepararla. */
  public static final Duration PREPARACION = Duration.ofHours(3);

  /** A media vuelta más un número entero de vueltas, el mismo impulso separa más en altura en el lugar del cruce. */
  private static final double[] VUELTAS_ANTES = {0.5, 1.5, 2.5, 4.5, 8.5, 14.5};

  private static final double[] METROS_POR_SEGUNDO = {0.01, 0.02, 0.05, 0.1, 0.2, 0.5};

  /** Cada recribado cuesta varios segundos: se prueban los impulsos más pequeños y ya. */
  private static final int RECRIBADOS_MAXIMOS = 3;

  private static final Duration ALREDEDOR = Duration.ofMinutes(20);

  /**
   * La maniobra encontrada.
   *
   * @param vueltasAntes cuántas vueltas a la Tierra antes del cruce
   * @param probabilidad la de ese cruce tras la maniobra; cero si ya no pasan a menos de 5 km
   * @param distanciaKm nula si ya no pasan a menos de 5 km
   * @param cambioAlturaKm cuánto sube o baja la órbita, de media
   * @param parejas cuántas se han vuelto a revisar con la órbita nueva
   * @param descartadas impulsos más pequeños que valían para este cruce, pero creaban otra alerta
   */
  public record Plan(
      Impulso impulso,
      double vueltasAntes,
      double probabilidad,
      Double distanciaKm,
      double cambioAlturaKm,
      long parejas,
      int descartadas) {}

  private record Opcion(Impulso impulso, double vueltas, Elementos orbita, double probabilidad, Double distanciaKm) {}

  private final Map<Integer, Elementos> catalogo;
  private final IntToDoubleFunction radioM;
  private final Instant inicio;
  private final Instant fin;

  /**
   * @param radioM radio supuesto de cada objeto, en metros
   * @param fin hasta cuándo se comprueba que la órbita nueva no crea otra alerta
   */
  public Planificador(Map<Integer, Elementos> catalogo, IntToDoubleFunction radioM, Instant inicio, Instant fin) {
    this.catalogo = catalogo;
    this.radioM = radioM;
    this.inicio = inicio;
    this.fin = fin;
  }

  /** Nulo si ninguno de los impulsos probados sirve, o si ya no da tiempo. */
  public Plan planear(Acercamiento cruce) {
    var original = catalogo.get(cruce.principal());
    var opciones = opciones(cruce, original);
    int descartadas = 0;
    for (Opcion o : opciones.subList(0, Math.min(RECRIBADOS_MAXIMOS, opciones.size()))) {
      var conCambio = new HashMap<>(catalogo);
      conCambio.put(original.norad(), o.orbita());
      var r = cribar(conCambio, original.norad(), o.impulso().momento(), Duration.between(o.impulso().momento(), fin));
      boolean limpia = r.acercamientos().stream().noneMatch(a -> peligro(valorar(a, original, conCambio)));
      if (limpia) {
        return new Plan(o.impulso(), o.vueltas(), o.probabilidad(), o.distanciaKm(), cambioAlturaKm(o, original), r.parejas(), descartadas);
      }
      descartadas++;
    }
    return null;
  }

  /** Se compara con la órbita sin impulso en ese mismo momento: el rozamiento ya la ha bajado algo desde la fecha de los datos. */
  private static double cambioAlturaKm(Opcion o, Elementos original) {
    return o.orbita().semiejeKm() - new Impulso(o.impulso().momento(), 0).aplicar(original).semiejeKm();
  }

  /** Las que quitan el peligro de este cruce, de menor a mayor impulso. A igualdad, la más tardía: da tiempo a tener datos mejores. */
  private List<Opcion> opciones(Acercamiento cruce, Elementos original) {
    double vueltaS = 86400 / original.movimientoMedio();
    var opciones = new ArrayList<Opcion>();
    for (double vueltas : VUELTAS_ANTES) {
      var momento = cruce.tca().minusMillis(Math.round(vueltas * vueltaS * 1000));
      if (momento.isBefore(inicio.plus(PREPARACION))) {
        break;
      }
      for (double tamano : METROS_POR_SEGUNDO) {
        for (double dv : new double[] {tamano, -tamano}) {
          var impulso = new Impulso(momento, dv);
          var orbita = impulso.aplicar(original);
          var dos = Map.of(original.norad(), orbita, cruce.otro(), catalogo.get(cruce.otro()));
          var cerca = cribar(dos, original.norad(), cruce.tca().minus(ALREDEDOR), ALREDEDOR.multipliedBy(2)).acercamientos();
          var peor = cerca.stream().max(Comparator.comparingDouble(a -> probabilidad(valorar(a, original, dos))));
          double p = peor.map(a -> probabilidad(valorar(a, original, dos))).orElse(0.0);
          if (p < ReglaPorUmbrales.MEDIA) {
            opciones.add(new Opcion(impulso, vueltas, orbita, p, peor.map(Acercamiento::distanciaKm).orElse(null)));
          }
        }
      }
    }
    opciones.sort(Comparator.comparingDouble((Opcion o) -> Math.abs(o.impulso().metrosPorSegundo())).thenComparingDouble(Opcion::vueltas));
    return opciones;
  }

  private static Cribador.Resultado cribar(Map<Integer, Elementos> objetos, int principal, Instant desde, Duration ventana) {
    return new Cribador(Cribador.Ajustes.HABITUALES).cribar(List.of(principal), objetos, desde, ventana);
  }

  /** La maniobra no mejora los datos: su error sigue siendo el de la órbita original. */
  private Valoracion valorar(Acercamiento a, Elementos original, Map<Integer, Elementos> objetos) {
    var otro = objetos.get(a.otro());
    return ReglaPorUmbrales.valorar(
        a,
        Incertidumbre.de(original.nombre()).a(original.antiguedadDias(a.tca())),
        Incertidumbre.de(otro.nombre()).a(otro.antiguedadDias(a.tca())),
        radioM.applyAsDouble(a.principal()) + radioM.applyAsDouble(a.otro()));
  }

  private static boolean peligro(Valoracion v) {
    return v.propuesta() == Valoracion.Propuesta.MANIOBRA;
  }

  /** Un cruce lento no se puede valorar, así que no se da por bueno. */
  private static double probabilidad(Valoracion v) {
    return v.probabilidad() == null ? 1 : v.probabilidad();
  }
}
