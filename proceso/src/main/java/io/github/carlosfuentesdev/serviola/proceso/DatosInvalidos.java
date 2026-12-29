package io.github.carlosfuentesdev.serviola.proceso;

/** Lo descargado no es de fiar: esta pasada no se retoma ni publica nada. */
class DatosInvalidos extends RuntimeException {

  private static final long serialVersionUID = 1L;

  DatosInvalidos(String motivo) {
    super(motivo);
  }

  DatosInvalidos(RuntimeException causa) {
    super(causa.getMessage(), causa);
  }
}
