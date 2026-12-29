package io.github.carlosfuentesdev.serviola.nucleo.tiempo;

import java.time.Instant;
import java.util.List;
import org.orekit.data.LazyLoadedDataContext;
import org.orekit.frames.Frame;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.DateComponents;
import org.orekit.time.OffsetModel;
import org.orekit.time.TimeScale;

/**
 * Escala de tiempo y sistema de referencia de los elementos públicos.
 *
 * <p>Orekit suele leer los segundos intercalares de un fichero aparte. Aquí van en el código: son 28, no cambian desde 2017 y
 * así el cálculo no depende de ninguna descarga.
 */
public final class Tiempo {

  /** Fecha de entrada en vigor y diferencia TAI − UTC en segundos, según el IERS. */
  private static final List<OffsetModel> SEGUNDOS_INTERCALARES =
      List.of(
          desde(1972, 1, 10),
          desde(1972, 7, 11),
          desde(1973, 1, 12),
          desde(1974, 1, 13),
          desde(1975, 1, 14),
          desde(1976, 1, 15),
          desde(1977, 1, 16),
          desde(1978, 1, 17),
          desde(1979, 1, 18),
          desde(1980, 1, 19),
          desde(1981, 7, 20),
          desde(1982, 7, 21),
          desde(1983, 7, 22),
          desde(1985, 7, 23),
          desde(1988, 1, 24),
          desde(1990, 1, 25),
          desde(1991, 1, 26),
          desde(1992, 7, 27),
          desde(1993, 7, 28),
          desde(1994, 7, 29),
          desde(1996, 1, 30),
          desde(1997, 7, 31),
          desde(1999, 1, 32),
          desde(2006, 1, 33),
          desde(2009, 1, 34),
          desde(2012, 7, 35),
          desde(2015, 7, 36),
          desde(2017, 1, 37));

  private static final LazyLoadedDataContext CONTEXTO = contexto();

  public static final TimeScale UTC = CONTEXTO.getTimeScales().getUTC();

  /** Sistema en el que SGP4 da las posiciones. */
  public static final Frame TEME = CONTEXTO.getFrames().getTEME();

  private Tiempo() {}

  public static AbsoluteDate fecha(Instant instante) {
    return new AbsoluteDate(instante, UTC);
  }

  /** Suma segundos con decimales a un instante, redondeando al nanosegundo. */
  public static Instant mas(Instant instante, double segundos) {
    return instante.plusNanos(Math.round(segundos * 1e9));
  }

  private static LazyLoadedDataContext contexto() {
    var contexto = new LazyLoadedDataContext();
    contexto.getTimeScales().addUTCTAIOffsetsLoader(() -> SEGUNDOS_INTERCALARES);
    return contexto;
  }

  private static OffsetModel desde(int anio, int mes, int segundos) {
    return new OffsetModel(new DateComponents(anio, mes, 1), segundos);
  }
}
