package io.github.carlosfuentesdev.serviola.proceso;

import io.github.carlosfuentesdev.serviola.nucleo.alerta.Enlazador.Conocida;
import io.github.carlosfuentesdev.serviola.nucleo.catalogo.Satcat;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.ReglaPorUmbrales;
import io.github.carlosfuentesdev.serviola.nucleo.riesgo.Tamanos;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;

/** Lo que se ha dicho hasta ahora y lo que se dice hoy, en PostgreSQL. */
@Component
class Historia {

  private static final Pattern COLUMNAS = Pattern.compile("[a-z0-9_]+(,[a-z0-9_]+)*");

  /** Una alerta que desaparece de la lista y vuelve en este plazo sigue siendo la misma. */
  private static final Duration MEMORIA = Duration.ofDays(8);

  /** Lo de hoy tal como se guarda en el registro. Solo entra lo que aún no ha ocurrido. */
  private static final String PREDICCIONES =
      """
      copy (select * from hoy where tca > now() order by tca, alerta) to stdout with (format csv, header)
      """;

  private final JdbcClient sql;
  private final JdbcTemplate lotes;
  private final DataSource base;

  Historia(JdbcClient sql, JdbcTemplate lotes, DataSource base) {
    this.sql = sql;
    this.lotes = lotes;
    this.base = base;
  }

  void vaciar() {
    sql.sql("truncate version, prediccion, pasada").update();
  }

  void cargarPasada(Instant inicio, String resumen) {
    sql.sql("insert into pasada (inicio, resumen) values (?, ?::jsonb)").params(Timestamp.from(inicio), resumen).update();
  }

  /** Copia un fichero del registro. Las columnas salen de su cabecera, así que un fichero antiguo puede tener menos. */
  void cargarPredicciones(String cabecera, Reader csv) throws IOException, SQLException {
    if (!COLUMNAS.matcher(cabecera).matches()) {
      throw new IOException("Cabecera inesperada en el registro: " + cabecera);
    }
    copiar(c -> c.copyIn("copy prediccion (" + cabecera + ") from stdin with (format csv, header match)", csv));
  }

  /** Cada predicción vale hasta la pasada siguiente, que lo revisa todo. */
  void reconstruirVersiones() {
    sql.sql(
            """
            insert into version (alerta, vigencia, pasada)
            select p.alerta, tstzrange(s.inicio, s.siguiente), s.inicio
            from (select inicio, lead(inicio) over (order by inicio) as siguiente from pasada) s
            join prediccion p on p.pasada = s.inicio
            """)
        .update();
    lotes.execute("analyze pasada, prediccion, version");
  }

  /** Objetos del catálogo en la última pasada publicada. Nulo si es la primera. */
  Integer objetosDeLaAnterior() {
    return sql.sql("select (resumen #>> '{cribado,objetos}')::int from pasada order by inicio desc limit 1")
        .query(Integer.class)
        .optional()
        .orElse(null);
  }

  List<Conocida> conocidas(Instant pasada) {
    return sql.sql(
            """
            select distinct on (alerta) alerta, principal, otro, tca
            from prediccion where pasada > ? order by alerta, pasada desc
            """)
        .param(Timestamp.from(pasada.minus(MEMORIA)))
        .query((r, n) -> new Conocida(r.getString(1), r.getInt(2), r.getInt(3), r.getTimestamp(4).toInstant()))
        .list();
  }

  void guardarHoy(Instant pasada, List<Alerta> alertas) {
    sql.sql("delete from hoy").update();
    lotes.batchUpdate(
        """
        insert into hoy (pasada, alerta, principal, otro, tca, distancia_km, radial_km, transversal_km, normal_km, velocidad_kms,
          edad_principal_dias, edad_otro_dias, radio_m, x_km, y_km, cxx_km2, cxy_km2, cyy_km2, probabilidad, peor_caso,
          propuesta, motivos, metodo)
        values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """,
        alertas.stream().map(a -> fila(pasada, a)).toList());
  }

  private static Object[] fila(Instant pasada, Alerta a) {
    var c = a.cruce();
    var v = a.valoracion();
    return new Object[] {
      Timestamp.from(pasada),
      a.id(),
      c.principal(),
      c.otro(),
      Timestamp.from(c.tca().truncatedTo(ChronoUnit.MILLIS)),
      c.distanciaKm(),
      c.radialKm(),
      c.transversalKm(),
      c.normalKm(),
      c.velocidadKms(),
      a.edadPrincipal(),
      a.edadOtro(),
      v.radioM(),
      v.plano().x(),
      v.plano().y(),
      v.plano().cxx(),
      v.plano().cxy(),
      v.plano().cyy(),
      visible(v.probabilidad()),
      visible(v.peorCaso()),
      v.propuesta().name(),
      v.motivos().stream().map(Enum::name).collect(Collectors.joining(" ")),
      ReglaPorUmbrales.VERSION
    };
  }

  /** Por debajo de 1e-30 la cifra no significa nada y no cabe en un «real». */
  private static Double visible(Double probabilidad) {
    return probabilidad == null || probabilidad >= 1e-30 ? probabilidad : Double.valueOf(0);
  }

  void escribirPredicciones(Writer destino) throws IOException, SQLException {
    copiar(c -> c.copyOut(PREDICCIONES, destino));
  }

  void guardarParte(String nombre, String json) {
    sql.sql("insert into parte values (?, ?::jsonb) on conflict (nombre) do update set contenido = excluded.contenido")
        .params(nombre, json)
        .update();
  }

  String parte(String nombre) {
    return sql.sql("select contenido::text from parte where nombre = ?").param(nombre).query(String.class).optional().orElse("null");
  }

  /** Lo que la web necesita de cada alerta, con lo que se decía de ella en la pasada anterior. */
  List<Vista.Alerta> vista(Satcat satcat, Tamanos tamanos) {
    return sql.sql(
            """
            select h.*, a.desde, u.distancia_km as antes_km, u.propuesta as antes_propuesta
            from hoy h
            left join lateral (select min(pasada) as desde from prediccion p where p.alerta = h.alerta) a on true
            left join lateral (
              select distancia_km, propuesta from prediccion p where p.alerta = h.alerta order by pasada desc limit 1) u on true
            where h.tca > now()
            order by case h.propuesta when 'MANIOBRA' then 1 when 'VIGILAR' then 2 else 3 end,
              h.probabilidad desc nulls last, h.peor_caso desc nulls last, h.distancia_km
            """)
        .query((r, n) -> Vista.alerta(r, satcat, tamanos))
        .list();
  }

  /**
   * Lo dicho frente a lo que acabó pasando.
   *
   * <p>«Lo que pasó» es nuestra última estimación antes del cruce: con datos públicos no hay otra. Solo cuentan los cruces en que esa estimación
   * se hizo en las últimas 36 horas, y las antelaciones a las que el sistema ya estaba en marcha.
   */
  List<Acierto> aciertos(Instant ahora) {
    return sql.sql(
            """
            with cerrada as (
              select distinct on (alerta) alerta, tca, distancia_km
              from prediccion where tca < :ahora and tca - pasada < interval '36 hours'
              order by alerta, pasada desc)
            select h.horas,
              count(*) as cerradas,
              count(p.alerta) as anunciadas,
              percentile_cont(0.5) within group (order by abs(p.distancia_km - c.distancia_km)) as error_mediano_km,
              count(*) filter (where c.distancia_km < 1) as cercanas,
              count(*) filter (where c.distancia_km < 1 and p.propuesta in ('MANIOBRA', 'VIGILAR')) as cercanas_avisadas,
              count(*) filter (where c.distancia_km < 1 and p.propuesta = 'DESCARTAR') as cercanas_descartadas
            from (values (24), (48), (72), (120)) h (horas)
            join cerrada c on c.tca - make_interval(hours => h.horas) >= (select min(inicio) from pasada)
            left join version v on v.alerta = c.alerta and v.vigencia @> c.tca - make_interval(hours => h.horas)
            left join prediccion p on p.alerta = v.alerta and p.pasada = v.pasada
            group by h.horas order by h.horas
            """)
        .param("ahora", Timestamp.from(ahora))
        .query(
            (r, n) ->
                new Acierto(
                    r.getInt("horas"),
                    r.getInt("cerradas"),
                    r.getInt("anunciadas"),
                    r.getObject("error_mediano_km", Double.class),
                    r.getInt("cercanas"),
                    r.getInt("cercanas_avisadas"),
                    r.getInt("cercanas_descartadas")))
        .list();
  }

  /**
   * Resultado a una antelación.
   *
   * @param cerradas cruces ya pasados
   * @param anunciadas los que ya estaban en la lista con esa antelación
   * @param cercanas los que acabaron a menos de un kilómetro
   */
  record Acierto(
      int horas,
      int cerradas,
      int anunciadas,
      Double errorMedianoKm,
      int cercanas,
      int cercanasAvisadas,
      int cercanasDescartadas) {}

  /** Tamaño del registro, sin contar la pasada de hoy. */
  record Registro(int pasadas, Instant primera, long predicciones) {}

  Registro registro() {
    return sql.sql("select count(*), min(inicio), (select count(*) from prediccion) from pasada")
        .query(
            (r, n) -> {
              var primera = r.getTimestamp(2);
              return new Registro(r.getInt(1), primera == null ? null : primera.toInstant(), r.getLong(3));
            })
        .single();
  }

  private interface Copia {
    void con(CopyManager copia) throws SQLException, IOException;
  }

  /** Usa la conexión de la transacción en curso. */
  private void copiar(Copia copia) throws SQLException, IOException {
    var conexion = DataSourceUtils.getConnection(base);
    try {
      copia.con(conexion.unwrap(PGConnection.class).getCopyAPI());
    } finally {
      DataSourceUtils.releaseConnection(conexion, base);
    }
  }
}
