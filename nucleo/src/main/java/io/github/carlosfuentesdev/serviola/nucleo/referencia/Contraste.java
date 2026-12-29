package io.github.carlosfuentesdev.serviola.nucleo.referencia;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compara el cribado propio con SOCRATES en los dos sentidos: lo que se nos escapa y lo que damos de más.
 *
 * <p>Solo cuentan las parejas en que ambos partimos de los mismos datos. Con datos de otra hora la lista cambia mucho y la
 * diferencia no diría nada del método. Por eso el resultado lleva siempre sus denominadores.
 *
 * @param deSocrates acercamientos de SOCRATES con algún satélite vigilado, dentro de la ventana
 * @param deSocratesComparables los que parten de los mismos datos que los nuestros
 * @param encontrados de los comparables, los que también damos nosotros
 * @param propios acercamientos nuestros en la ventana
 * @param propiosComparables los nuestros cuyos dos objetos tenían los mismos datos en SOCRATES
 * @param escapados comparables de SOCRATES que no damos
 * @param deMas comparables nuestros que SOCRATES no da
 */
public record Contraste(
    int deSocrates,
    int deSocratesComparables,
    int encontrados,
    int propios,
    int propiosComparables,
    double distanciaMedianaM,
    double distanciaMaximaM,
    double instanteMaximoS,
    List<Socrates.Fila> escapados,
    List<Acercamiento> deMas) {

  /** La antigüedad de SOCRATES está redondeada a 86 s; con la mediana, medio paso basta. */
  private static final Duration MISMOS_DATOS = Duration.ofSeconds(45);

  private static final Duration MISMO_CRUCE = Duration.ofSeconds(5);

  public static Contraste entre(
      List<Socrates.Fila> socrates,
      List<Acercamiento> propios,
      Map<Integer, Elementos> catalogo,
      Collection<Integer> vigilados,
      Instant inicio,
      Instant fin) {
    Set<Integer> iguales = conLosMismosDatos(socrates, catalogo);
    var interesan = new HashSet<>(vigilados);
    interesan.retainAll(catalogo.keySet());

    var suyos =
        socrates.stream()
            .filter(f -> interesan.contains(f.a()) || interesan.contains(f.b()))
            .filter(f -> dentro(f.tca(), inicio, fin))
            .toList();
    var nuestros = propios.stream().filter(p -> dentro(p.tca(), inicio, fin)).toList();
    var suyosComparables = suyos.stream().filter(f -> iguales.contains(f.a()) && iguales.contains(f.b())).toList();
    var nuestrosComparables =
        nuestros.stream().filter(p -> iguales.contains(p.principal()) && iguales.contains(p.otro())).toList();

    var escapados = new ArrayList<Socrates.Fila>();
    var distancias = new ArrayList<Double>();
    double instanteMaximo = 0;
    for (Socrates.Fila f : suyosComparables) {
      var propio = nuestros.stream().filter(p -> mismo(p, f)).findFirst();
      if (propio.isEmpty()) {
        escapados.add(f);
      } else {
        distancias.add(Math.abs(propio.get().distanciaKm() - f.distanciaKm()) * 1000);
        instanteMaximo = Math.max(instanteMaximo, segundos(propio.get().tca(), f.tca()));
      }
    }
    var deMas = nuestrosComparables.stream().filter(p -> suyos.stream().noneMatch(f -> mismo(p, f))).toList();
    distancias.sort(null);
    return new Contraste(
        suyos.size(),
        suyosComparables.size(),
        distancias.size(),
        nuestros.size(),
        nuestrosComparables.size(),
        distancias.isEmpty() ? Double.NaN : distancias.get(distancias.size() / 2),
        distancias.isEmpty() ? Double.NaN : distancias.getLast(),
        instanteMaximo,
        List.copyOf(escapados),
        deMas);
  }

  /** Objetos para los que SOCRATES usó los mismos datos que hay en este catálogo. */
  public static Set<Integer> conLosMismosDatos(List<Socrates.Fila> socrates, Map<Integer, Elementos> catalogo) {
    var iguales = new HashSet<Integer>();
    Socrates.epocas(socrates)
        .forEach(
            (id, epoca) -> {
              var propios = catalogo.get(id);
              if (propios != null && Duration.between(propios.epoca(), epoca).abs().compareTo(MISMOS_DATOS) <= 0) {
                iguales.add(id);
              }
            });
    return iguales;
  }

  private static boolean mismo(Acercamiento propio, Socrates.Fila f) {
    return propio.mismaPareja(f.a(), f.b()) && segundos(propio.tca(), f.tca()) <= MISMO_CRUCE.toSeconds();
  }

  private static double segundos(Instant a, Instant b) {
    return Math.abs(Duration.between(a, b).toNanos()) / 1e9;
  }

  private static boolean dentro(Instant t, Instant inicio, Instant fin) {
    return !t.isBefore(inicio) && t.isBefore(fin);
  }
}
