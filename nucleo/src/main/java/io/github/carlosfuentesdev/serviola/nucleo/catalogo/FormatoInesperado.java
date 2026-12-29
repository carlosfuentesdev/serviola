package io.github.carlosfuentesdev.serviola.nucleo.catalogo;

/** El fichero descargado no tiene la forma acordada: hay que apartarlo y avisar, no interpretarlo. */
public class FormatoInesperado extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public FormatoInesperado(String mensaje) {
    super(mensaje);
  }
}
