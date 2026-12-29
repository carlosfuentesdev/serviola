package io.github.carlosfuentesdev.serviola.proceso;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** Servidor local que imita las cinco descargas y apunta cada petición. */
final class CelestrakDeMentira implements AutoCloseable {

  final List<String> peticiones = Collections.synchronizedList(new ArrayList<>());
  final Map<Fuente, String> contenido = Collections.synchronizedMap(new EnumMap<>(Fuente.class));
  final Map<Fuente, Integer> respuesta = Collections.synchronizedMap(new EnumMap<>(Fuente.class));
  /** Etiqueta que traía cada petición a GCAT; vacía si no traía. */
  final List<String> peticionesGcat = Collections.synchronizedList(new ArrayList<>());
  volatile String gcat = "";
  volatile int respuestaGcat = 200;
  private final HttpServer servidor;

  CelestrakDeMentira() throws IOException {
    servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    servidor.createContext("/", this::atender);
    servidor.start();
  }

  URI direccion() {
    return URI.create("http://127.0.0.1:" + servidor.getAddress().getPort());
  }

  private void atender(HttpExchange e) throws IOException {
    try (e) {
      String ruta = e.getRequestURI().toString();
      if (ruta.equals("/gcat.tsv")) {
        atenderGcat(e);
        return;
      }
      peticiones.add(e.getRequestHeaders().getFirst("User-Agent") + " " + ruta);
      for (Fuente f : Fuente.values()) {
        if (f.ruta.equals(ruta)) {
          int codigo = respuesta.getOrDefault(f, 200);
          var cuerpo = comprimir(contenido.getOrDefault(f, ""));
          e.getResponseHeaders().add("Content-Encoding", "gzip");
          e.getResponseHeaders().add("Location", "/otro");
          e.sendResponseHeaders(codigo, cuerpo.length);
          e.getResponseBody().write(cuerpo);
          return;
        }
      }
      e.sendResponseHeaders(404, -1);
    }
  }

  private void atenderGcat(HttpExchange e) throws IOException {
    var etiqueta = e.getRequestHeaders().getFirst("If-None-Match");
    peticionesGcat.add(etiqueta == null ? "" : etiqueta);
    var actual = '"' + Integer.toHexString(gcat.hashCode()) + '"';
    if (respuestaGcat != 200 || actual.equals(etiqueta)) {
      e.sendResponseHeaders(respuestaGcat != 200 ? respuestaGcat : 304, -1);
      return;
    }
    var cuerpo = gcat.getBytes(StandardCharsets.UTF_8);
    e.getResponseHeaders().add("ETag", actual);
    e.sendResponseHeaders(200, cuerpo.length);
    e.getResponseBody().write(cuerpo);
  }

  private static byte[] comprimir(String texto) throws IOException {
    var bytes = new ByteArrayOutputStream();
    try (var gzip = new GZIPOutputStream(bytes)) {
      gzip.write(texto.getBytes(StandardCharsets.UTF_8));
    }
    return bytes.toByteArray();
  }

  @Override
  public void close() {
    servidor.stop(0);
  }
}
