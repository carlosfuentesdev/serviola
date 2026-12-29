package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Elementos;
import io.github.carlosfuentesdev.serviola.nucleo.cribado.Acercamiento;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Incertidumbre;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamanos;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Valoracion;

/** Un acercamiento con su identificador, la edad de los datos en el momento del cruce y lo que se propone. */
record Alerta(String id, Acercamiento cruce, double edadPrincipal, double edadOtro, Valoracion valoracion) {

  static Alerta de(String id, Acercamiento cruce, Elementos principal, Elementos otro, Tamanos tamanos) {
    double edadPrincipal = principal.antiguedadDias(cruce.tca());
    double edadOtro = otro.antiguedadDias(cruce.tca());
    double radio = tamanos.de(principal.norad()).radioM() + tamanos.de(otro.norad()).radioM();
    var valoracion =
        ReglaPorUmbrales.valorar(
            cruce,
            Incertidumbre.de(principal.nombre()).a(edadPrincipal),
            Incertidumbre.de(otro.nombre()).a(edadOtro),
            radio);
    return new Alerta(id, cruce, edadPrincipal, edadOtro, valoracion);
  }
}
