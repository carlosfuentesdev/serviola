package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.PlanoDelCruce;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Probabilidad;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamano;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamanos;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/** Forma en que las alertas llegan a la web. */
final class Vista {

  /** Lo que se examina con fechas pasadas en el módulo «historico»: si acaban a menos de esto. */
  private static final double CERCA_KM = 1;

  private Vista() {}

  /**
   * Uno de los dos objetos.
   *
   * @param tamano de dónde sale su radio
   */
  record Objeto(int norad, String nombre, Satcat.Tipo tipo, double edadDatosDias, double radioM, Tamano.Origen tamano) {}

  /** Plano del cruce: separación y varianzas, en km y km². */
  record Plano(double x, double y, double cxx, double cxy, double cyy) {}

  /** Lo que se decía la última vez que salió. */
  record Antes(double distanciaKm, String propuesta) {}

  /**
   * Una alerta.
   *
   * @param cerca probabilidad de que acaben a menos de un kilómetro; nula si el cruce es demasiado lento
   * @param desde primera pasada en que salió; nula si es nueva
   */
  record Alerta(
      String id,
      Objeto principal,
      Objeto otro,
      Instant tca,
      double distanciaKm,
      double alturaKm,
      double velocidadKms,
      double radioM,
      Double probabilidad,
      Double peorCaso,
      Double cerca,
      String propuesta,
      List<String> motivos,
      Plano plano,
      Instant desde,
      Antes antes) {}

  static Alerta alerta(ResultSet r, Satcat satcat, Tamanos tamanos) throws SQLException {
    Timestamp desde = r.getTimestamp("desde");
    var plano = new Plano(numero(r, "x_km"), numero(r, "y_km"), numero(r, "cxx_km2"), numero(r, "cxy_km2"), numero(r, "cyy_km2"));
    Double probabilidad = numero(r, "probabilidad");
    return new Alerta(
        r.getString("alerta"),
        objeto(satcat, tamanos, r.getInt("principal"), numero(r, "edad_principal_dias")),
        objeto(satcat, tamanos, r.getInt("otro"), numero(r, "edad_otro_dias")),
        r.getTimestamp("tca").toInstant(),
        numero(r, "distancia_km"),
        numero(r, "radial_km"),
        numero(r, "velocidad_kms"),
        numero(r, "radio_m"),
        probabilidad,
        numero(r, "peor_caso"),
        probabilidad == null ? null : cerca(plano),
        r.getString("propuesta"),
        List.of(r.getString("motivos").split(" ")),
        plano,
        desde == null ? null : desde.toInstant(),
        desde == null ? null : new Antes(numero(r, "antes_km"), r.getString("antes_propuesta")));
  }

  private static double cerca(Plano p) {
    var ejes = new PlanoDelCruce(p.x(), p.y(), p.cxx(), p.cxy(), p.cyy(), Double.NaN).ejesPrincipales();
    return Probabilidad.deAcabarAMenosDe(ejes, CERCA_KM);
  }

  private static Objeto objeto(Satcat satcat, Tamanos tamanos, int norad, double edad) {
    var ficha = satcat.ficha(norad);
    var t = tamanos.de(norad);
    return ficha == null
        ? new Objeto(norad, "Objeto " + norad, Satcat.Tipo.DESCONOCIDO, edad, t.radioM(), t.origen())
        : new Objeto(norad, ficha.nombre(), ficha.tipo(), edad, t.radioM(), t.origen());
  }

  /** Por el texto, un «real» conserva sus cifras. Convertido a doble precisión, 0,1 pasaría a 0,10000000149. */
  private static Double numero(ResultSet r, String columna) throws SQLException {
    String texto = r.getString(columna);
    return texto == null ? null : Double.valueOf(texto);
  }
}
