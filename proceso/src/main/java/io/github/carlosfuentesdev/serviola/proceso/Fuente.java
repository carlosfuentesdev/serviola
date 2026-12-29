package io.github.carlosfuentesdev.serviola.proceso;

import java.util.List;

/** Los ficheros que se descargan, en este orden y una sola vez por pasada. */
enum Fuente {
  ACTIVOS("activos", "/NORAD/elements/gp.php?GROUP=active&FORMAT=csv", true),
  RESTOS("restos", "/NORAD/elements/gp.php?NAME=DEB&FORMAT=csv", true),
  COHETES("cohetes", "/NORAD/elements/gp.php?NAME=R%2FB&FORMAT=csv", true),
  SATCAT("satcat", "/pub/satcat.csv", true),
  /** Solo sirve para examinar el cribado: si falta, la pasada sigue. */
  SOCRATES("socrates", "/SOCRATES/sort-minRange.csv", false);

  static final List<Fuente> ELEMENTOS = List.of(ACTIVOS, RESTOS, COHETES);

  final String nombre;
  final String ruta;
  final boolean obligatoria;

  Fuente(String nombre, String ruta, boolean obligatoria) {
    this.nombre = nombre;
    this.ruta = ruta;
    this.obligatoria = obligatoria;
  }
}
