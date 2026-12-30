package io.github.carlosfuentesdev.serviola.nucleo.cribado;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.stream.IntStream;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.junit.jupiter.api.Test;

class CribadorTest {

  private static final Instant INICIO = Instant.parse("2026-12-29T00:00:00Z");
  private static final Duration VENTANA = Duration.ofHours(12);
  private static final double UMBRAL_KM = 100;

  /** Órbitas inventadas entre 540 y 570 km, y una pareja que vuela casi junta. */
  private static Map<Integer, Elementos> poblacion() {
    var azar = new Random(20261229);
    var catalogo = new TreeMap<Integer, Elementos>();
    for (int id = 1; id <= 50; id++) {
      catalogo.put(
          id,
          objeto(id, 15.05 + 0.1 * azar.nextDouble(), 0.002 * azar.nextDouble(), 40 + 70 * azar.nextDouble(),
              360 * azar.nextDouble(), 360 * azar.nextDouble(), 360 * azar.nextDouble()));
    }
    catalogo.put(51, objeto(51, 15.1, 0.0010, 97.5, 10, 20, 30));
    catalogo.put(52, objeto(52, 15.1, 0.0012, 97.5, 10, 20, 30.1));
    return catalogo;
  }

  /** Las épocas varían de un objeto a otro, salvo en la pareja que vuela junta. */
  private static Elementos objeto(int id, double n, double e, double i, double nodo, double perigeo, double anomalia) {
    return new Elementos(
        id, "PRUEBA " + id, "2026-001A", INICIO.minusSeconds(id > 50 ? 3600 : 360L * id), n, e, i, nodo, perigeo, anomalia, 1e-4, 0, 0, 999, 1);
  }

  private record Cruce(int a, int b, double segundos, double km) {}

  @Test
  void encuentraLosMismosCrucesQueLaFuerzaBruta() {
    var catalogo = poblacion();
    var vigilados = List.of(1, 2, 3, 4, 5, 6, 7, 8, 51);

    var resultado = new Cribador(new Cribador.Ajustes(60, UMBRAL_KM, 25, 300)).cribar(vigilados, catalogo, INICIO, VENTANA);
    var esperados = fuerzaBruta(vigilados, catalogo);

    assertThat(esperados).hasSizeGreaterThan(20);
    assertThat(resultado.incompletos()).isEmpty();
    for (Cruce c : esperados) {
      assertThat(resultado.acercamientos())
          .as("cruce %s", c)
          .filteredOn(x -> x.mismaPareja(c.a(), c.b()) && Math.abs(segundos(x) - c.segundos()) < 1)
          .singleElement()
          .satisfies(x -> assertThat(Math.abs(x.distanciaKm() - c.km())).isLessThan(1e-4));
    }
    assertThat(resultado.acercamientos().stream().filter(x -> x.distanciaKm() < UMBRAL_KM - 0.1 && lejosDelBorde(segundos(x))))
        .hasSameSizeAs(esperados);
  }

  @Test
  void separacionYVelocidadCuadran() {
    var catalogo = poblacion();
    var resultado =
        new Cribador(new Cribador.Ajustes(60, UMBRAL_KM, 25, 300)).cribar(List.of(1, 2, 3), catalogo, INICIO, VENTANA);

    assertThat(resultado.acercamientos()).isNotEmpty().allSatisfy(x -> {
      double suma = x.radialKm() * x.radialKm() + x.transversalKm() * x.transversalKm() + x.normalKm() * x.normalKm();
      assertThat(Math.sqrt(suma)).isCloseTo(x.distanciaKm(), org.assertj.core.api.Assertions.within(1e-9));
      // En el momento de máxima cercanía, separación y velocidad relativa son perpendiculares.
      Vector3D d = x.estadoOtro().getPosition().subtract(x.estadoPrincipal().getPosition());
      Vector3D v = x.estadoOtro().getVelocity().subtract(x.estadoPrincipal().getVelocity());
      assertThat(Math.abs(d.normalize().dotProduct(v.normalize()))).isLessThan(1e-3);
    });
  }

  @Test
  void dosVigiladosSalenUnaSolaVezYElOrdenNoImporta() {
    var catalogo = poblacion();
    var cribador = new Cribador(new Cribador.Ajustes(60, UMBRAL_KM, 25, 300));

    var uno = cribador.cribar(List.of(51, 52), catalogo, INICIO, VENTANA).acercamientos();
    var otro = cribador.cribar(List.of(52, 51), catalogo, INICIO, VENTANA).acercamientos();

    assertThat(uno).filteredOn(x -> x.mismaPareja(51, 52)).isNotEmpty().allSatisfy(x -> assertThat(x.principal()).isEqualTo(51));
    assertThat(uno).extracting(Acercamiento::tca).isEqualTo(otro.stream().map(Acercamiento::tca).toList());
  }

  @Test
  void unaOrbitaMuyDistintaNiSeMira() {
    var catalogo = new TreeMap<>(Map.of(1, objeto(1, 15.1, 0.001, 97, 0, 0, 0), 2, objeto(2, 1.0027, 0.0001, 0, 0, 0, 0)));

    var resultado = new Cribador(Cribador.Ajustes.HABITUALES).cribar(List.of(1), catalogo, INICIO, VENTANA);

    assertThat(resultado.parejas()).isZero();
    assertThat(resultado.acercamientos()).isEmpty();
  }

  @Test
  void unSateliteQueCaeSeCruzaConLosDeMasAbajo() {
    // Como el Starlink que se perdía: al principio va casi 40 km por encima, y baja unos 6 km al día.
    var catalogo = new TreeMap<Integer, Elementos>();
    for (int id = 1; id <= 72; id++) {
      catalogo.put(id, new Elementos(id, "PRUEBA " + id, "2026-001A", INICIO, 15.7935, 1e-4, 97.4, 97.6, 0, 5 * id, 1e-5, 0, 0, 999, 1));
    }
    var vigilados = List.copyOf(catalogo.keySet());
    var cae = new Elementos(100, "PRUEBA QUE CAE", "2026-001B", INICIO, 15.6656, 1e-4, 53.2, 323.3, 73.8, 235.8, 0.0085, 0, 0, 999, 1);
    catalogo.put(100, cae);
    var ventana = Duration.ofDays(8);

    var normal = new Cribador(new Cribador.Ajustes(60, 20, 25, 60)).cribar(vigilados, catalogo, INICIO, ventana);
    var sinFiltro = new Cribador(new Cribador.Ajustes(60, 20, 5000, 60)).cribar(vigilados, catalogo, INICIO, ventana);

    assertThat(cae.radioPerigeoKm() - catalogo.get(1).radioApogeoKm()).isGreaterThan(30);
    assertThat(sinFiltro.acercamientos()).filteredOn(x -> x.otro() == 100).isNotEmpty();
    assertThat(normal.acercamientos()).extracting(Acercamiento::otro, Acercamiento::principal, Acercamiento::tca)
        .isEqualTo(sinFiltro.acercamientos().stream().map(x -> org.assertj.core.groups.Tuple.tuple(x.otro(), x.principal(), x.tca())).toList());
  }

  /** Referencia independiente: distancias segundo a segundo, sin velocidades, y búsqueda ternaria del mínimo. */
  private static List<Cruce> fuerzaBruta(List<Integer> vigilados, Map<Integer, Elementos> catalogo) {
    var cero = Tiempo.fecha(INICIO);
    int n = (int) VENTANA.toSeconds() + 1;
    var posiciones = new TreeMap<Integer, Vector3D[]>();
    catalogo.forEach((id, e) -> {
      var t = new Trayectoria(e, cero);
      posiciones.put(id, IntStream.range(0, n).mapToObj(s -> t.en(s).getPosition()).toArray(Vector3D[]::new));
    });
    var cruces = new ArrayList<Cruce>();
    for (int a : vigilados) {
      for (int b : catalogo.keySet()) {
        if (a == b || (vigilados.contains(b) && b < a)) {
          continue;
        }
        var pa = posiciones.get(a);
        var pb = posiciones.get(b);
        for (int s = 3; s < n - 3; s++) {
          double d = pa[s].distance(pb[s]);
          if (d < 200_000 && d <= pa[s - 1].distance(pb[s - 1]) && d < pa[s + 1].distance(pb[s + 1])) {
            var c = afinar(a, b, new Trayectoria(catalogo.get(a), cero), new Trayectoria(catalogo.get(b), cero), s);
            if (c.km() < UMBRAL_KM - 0.1 && lejosDelBorde(c.segundos())) {
              cruces.add(c);
            }
          }
        }
      }
    }
    return cruces;
  }

  private static Cruce afinar(int a, int b, Trayectoria ta, Trayectoria tb, double centro) {
    double lo = centro - 1;
    double hi = centro + 1;
    for (int i = 0; i < 80; i++) {
      double m1 = lo + (hi - lo) / 3;
      double m2 = hi - (hi - lo) / 3;
      if (distancia(ta, tb, m1) < distancia(ta, tb, m2)) {
        hi = m2;
      } else {
        lo = m1;
      }
    }
    return new Cruce(a, b, (lo + hi) / 2, distancia(ta, tb, (lo + hi) / 2) / 1000);
  }

  private static double distancia(Trayectoria a, Trayectoria b, double s) {
    return a.en(s).getPosition().distance(b.en(s).getPosition());
  }

  private static boolean lejosDelBorde(double segundos) {
    return segundos > 5 && segundos < VENTANA.toSeconds() - 5;
  }

  private static double segundos(Acercamiento x) {
    return Duration.between(INICIO, x.tca()).toNanos() / 1e9;
  }
}
