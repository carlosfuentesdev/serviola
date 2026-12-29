package io.github.carlosfuentesdev.serviola.proceso;

import java.io.IOException;

/** CelesTrak no ha dado un fichero imprescindible. Se prueba en la pasada siguiente, sin repetir lo que ya se descargó. */
class FuenteSinRespuesta extends IOException {

  private static final long serialVersionUID = 1L;

  FuenteSinRespuesta(Fuente fuente, IOException causa) {
    super("Falta " + fuente.nombre + ": " + (causa.getMessage() == null ? causa.getClass().getSimpleName() : causa.getMessage()), causa);
  }
}
