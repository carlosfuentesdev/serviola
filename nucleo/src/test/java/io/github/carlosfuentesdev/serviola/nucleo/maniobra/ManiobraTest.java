package io.github.carlosfuentesdev.serviola.nucleo.maniobra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Cribador;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.tiempo.Tiempo;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hipparchus.geometry.euclidean.threed.Rotation;
import org.hipparchus.geometry.euclidean.threed.RotationConvention;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.junit.jupiter.api.Test;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.utils.PVCoordinates;

class ManiobraTest {

  private static final Instant INICIO = Instant.parse("2026-12-29T00:00:00Z");
  private static final Elementos SATELITE = objeto(1, 97.5, 10, 30);

  private static Elementos objeto(int id, double inclinacion, double nodo, double anomalia) {
    return new Elementos(id, "PRUEBA " + id, "2026-001A", INICIO, 15.1, 0.001, inclinacion, nodo, 20, anomalia, 1e-4, 0, 0, 999, 1);
  }

  private static Vector3D posicion(Elementos e, Instant t) {
    return TLEPropagator.selectExtrapolator(e.tle(), Tiempo.TEME).getPVCoordinates(Tiempo.fecha(t)).getPosition();
  }

  @Test
  void sinImpulsoLaOrbitaEsLaMisma() {
    var igual = new Impulso(INICIO.plus(Duration.ofHours(20)), 0).aplicar(SATELITE);
    for (int horas : new int[] {20, 48, 96}) {
      var t = INICIO.plus(Duration.ofHours(horas));
      assertThat(posicion(igual, t).distance(posicion(SATELITE, t))).as("a las %d horas", horas).isLessThan(50);
    }
  }

  @Test
  void acelerarSubeLaOrbitaYLaRetrasa() {
    var momento = INICIO.plus(Duration.ofHours(6));
    double impulso = 0.1;
    var nueva = new Impulso(momento, impulso).aplicar(SATELITE);

    // Δa = 2·a·Δv/v
    double velocidad = 2 * Math.PI * SATELITE.semiejeKm() * SATELITE.movimientoMedio() / 86400 * 1000;
    double subida = 2 * SATELITE.semiejeKm() * impulso / velocidad;
    assertThat(nueva.semiejeKm() - SATELITE.semiejeKm()).isCloseTo(subida, within(subida * 0.05));

    // Se retrasa tres veces el impulso por el tiempo que pasa.
    var despues = momento.plus(Duration.ofDays(1));
    double retraso = posicion(nueva, despues).distance(posicion(SATELITE, despues));
    assertThat(retraso).isCloseTo(3 * impulso * 86400, within(3 * impulso * 86400 * 0.1));
  }

  /** Un objeto inventado que pasa a 50 m de esa órbita en ese instante, con el rumbo girado 70 grados. */
  private static Elementos enRumboDeChoque(int id, Elementos orbita, Instant cuando) {
    var pv = TLEPropagator.selectExtrapolator(orbita.tle(), Tiempo.TEME).getPVCoordinates(Tiempo.fecha(cuando));
    var arriba = pv.getPosition().normalize();
    var giro = new Rotation(arriba, Math.toRadians(70), RotationConvention.VECTOR_OPERATOR);
    return Impulso.desdeEstado(new PVCoordinates(pv.getPosition().add(50, arriba), giro.applyTo(pv.getVelocity())), cuando, objeto(id, 50, 0, 0));
  }

  private static final Instant FIN = INICIO.plus(Duration.ofDays(4));

  private static List<Acercamiento> cruces(Map<Integer, Elementos> catalogo) {
    return new Cribador(Cribador.Ajustes.HABITUALES).cribar(List.of(1), catalogo, INICIO, Duration.between(INICIO, FIN)).acercamientos();
  }

  private static Planificador planificador(Map<Integer, Elementos> catalogo) {
    return new Planificador(catalogo, norad -> 5, INICIO, FIN);
  }

  @Test
  void evitaUnChoqueConPocoImpulsoYSiAunDaTiempo() {
    var catalogo = new HashMap<>(Map.of(1, SATELITE));
    catalogo.put(2, enRumboDeChoque(2, SATELITE, INICIO.plus(Duration.ofHours(30))));
    var cruce = cruces(catalogo).stream().min(Comparator.comparingDouble(Acercamiento::distanciaKm)).orElseThrow();
    assertThat(cruce.distanciaKm()).isCloseTo(0.05, within(0.03));

    var plan = planificador(catalogo).planear(cruce);
    assertThat(plan).isNotNull();
    assertThat(plan.probabilidad()).isLessThan(ReglaPorUmbrales.MEDIA);
    assertThat(Math.abs(plan.impulso().metrosPorSegundo())).isLessThanOrEqualTo(0.5);
    assertThat(plan.impulso().momento()).isBetween(INICIO.plus(Planificador.PREPARACION), cruce.tca());
    assertThat(Math.signum(plan.cambioAlturaKm())).isEqualTo(Math.signum(plan.impulso().metrosPorSegundo()));

    catalogo.put(1, plan.impulso().aplicar(SATELITE));
    assertThat(cruces(catalogo)).noneMatch(c -> c.otro() == 2 && c.distanciaKm() < 0.2 && Duration.between(c.tca(), cruce.tca()).abs().toMinutes() < 20);
  }

  @Test
  void laSubidaNoCuentaLoQueLaOrbitaYaHabiaBajado() {
    // Mucho rozamiento y un impulso a más de un día de la fecha de los datos.
    var bajando = new Elementos(1, "PRUEBA 1", "2026-001A", INICIO, 15.1, 0.001, 97.5, 10, 20, 30, 3e-3, 0, 0, 999, 1);
    var catalogo = new HashMap<>(Map.of(1, bajando));
    catalogo.put(2, enRumboDeChoque(2, bajando, INICIO.plus(Duration.ofHours(40))));
    var cruce = cruces(catalogo).stream().min(Comparator.comparingDouble(Acercamiento::distanciaKm)).orElseThrow();

    var plan = new Planificador(catalogo, norad -> 5, INICIO.plus(Duration.ofHours(26)), FIN).planear(cruce);
    assertThat(plan).isNotNull();
    double sinImpulso = new Impulso(plan.impulso().momento(), 0).aplicar(bajando).semiejeKm();
    double esperado = 2 * plan.impulso().metrosPorSegundo() / (2 * Math.PI * bajando.movimientoMedio() / 86400) / 1000;
    // La caída natural hasta entonces pesa: contarla falsearía la cifra.
    assertThat(bajando.semiejeKm() - sinImpulso).isGreaterThan(Math.abs(esperado) * 0.1);
    assertThat(plan.cambioAlturaKm()).isCloseTo(esperado, within(Math.abs(esperado) * 0.05));
  }

  @Test
  void descartaLaManiobraQueCreaOtraAlerta() {
    var catalogo = new HashMap<>(Map.of(1, SATELITE));
    catalogo.put(2, enRumboDeChoque(2, SATELITE, INICIO.plus(Duration.ofHours(30))));
    var cruce = cruces(catalogo).stream().min(Comparator.comparingDouble(Acercamiento::distanciaKm)).orElseThrow();
    var primero = planificador(catalogo).planear(cruce);

    // Otro objeto, justo en el camino de la órbita nueva.
    var nueva = primero.impulso().aplicar(SATELITE);
    catalogo.put(3, enRumboDeChoque(3, nueva, INICIO.plus(Duration.ofHours(50))));
    var segundo = planificador(catalogo).planear(cruce);

    assertThat(segundo).isNotNull();
    assertThat(segundo.descartadas()).isPositive();
    assertThat(segundo.impulso()).isNotEqualTo(primero.impulso());
  }

  @Test
  void siQuedaPocoNoProponeNada() {
    var catalogo = new HashMap<>(Map.of(1, SATELITE));
    catalogo.put(2, enRumboDeChoque(2, SATELITE, INICIO.plus(Duration.ofHours(3))));
    var cruce = cruces(catalogo).stream().min(Comparator.comparingDouble(Acercamiento::distanciaKm)).orElseThrow();
    assertThat(planificador(catalogo).planear(cruce)).isNull();
  }
}
