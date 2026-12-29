package io.github.carlosfuentesdev.serviola.nucleo.riesgo;

import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion.Motivo;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion.Propuesta;
import java.util.ArrayList;
import java.util.List;

/**
 * Primera regla del proyecto: umbrales fijos sobre la probabilidad y sobre el peor caso.
 *
 * <p>Es la referencia que cualquier método posterior tiene que mejorar.
 */
public final class ReglaPorUmbrales {

  /** Cambia con cualquier retoque del cálculo: cada predicción guardada dice con qué versión se hizo. */
  public static final String VERSION = "umbrales-1";

  /** Nivel que usan muchas misiones en órbita baja para maniobrar, según Uriot y otros (ESA), arXiv 2008.03069. */
  public static final double ALTA = 1e-4;

  /** Nivel por debajo del cual el reto de la ESA deja de contar una alerta como de riesgo alto. */
  public static final double MEDIA = 1e-6;

  /** Si el error tarda más que esto en pasar por delante, el cruce no es «rápido». Un 5 % de una vuelta en órbita baja. */
  private static final double CRUCE_LENTO_S = 300;

  private static final double ERRORES_DE_MARGEN = 3;

  /** Por debajo de esta distancia, medida en errores al cuadrado, unos datos mejores subirían la probabilidad en vez de bajarla. */
  private static final double DENTRO_DEL_ERROR = 2;

  private ReglaPorUmbrales() {}

  public static Valoracion valorar(
      Acercamiento cruce, Incertidumbre.Sigmas principal, Incertidumbre.Sigmas otro, double radioM) {
    var plano = PlanoDelCruce.de(cruce, principal, otro);
    if (3 * plano.sigmaMaximaKm() / Math.max(cruce.velocidadKms(), 1e-6) > CRUCE_LENTO_S) {
      return new Valoracion(Propuesta.VIGILAR, List.of(Motivo.CRUCE_LENTO), null, null, radioM, plano);
    }
    var ejes = plano.ejesPrincipales();
    double probabilidad = Probabilidad.estimada(ejes, radioM);
    double peorCaso = Math.max(probabilidad, Probabilidad.peorCaso(ejes, radioM));

    boolean imprecisos = ejes.mahalanobis2() < DENTRO_DEL_ERROR;

    var motivos = new ArrayList<Motivo>();
    Propuesta propuesta;
    if (probabilidad >= ALTA) {
      propuesta = Propuesta.MANIOBRA;
      motivos.add(Motivo.PROBABILIDAD_ALTA);
    } else if (probabilidad >= MEDIA || peorCaso >= ALTA || imprecisos) {
      propuesta = Propuesta.VIGILAR;
      motivos.add(probabilidad >= MEDIA ? Motivo.PROBABILIDAD_MEDIA : Motivo.PROBABILIDAD_BAJA);
      if (peorCaso >= ALTA) {
        motivos.add(Motivo.PEOR_CASO_ALTO);
      }
      if (imprecisos) {
        motivos.add(Motivo.DATOS_IMPRECISOS);
      }
    } else {
      propuesta = Propuesta.DESCARTAR;
      motivos.add(Motivo.PROBABILIDAD_BAJA);
    }
    if (Math.abs(plano.y()) > ERRORES_DE_MARGEN * Math.sqrt(plano.cyy())) {
      motivos.add(Motivo.SEPARADOS_EN_ALTURA);
    }
    return new Valoracion(propuesta, List.copyOf(motivos), probabilidad, peorCaso, radioM, plano);
  }
}
