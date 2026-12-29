package io.github.carlosfuentesdev.serviola.proceso;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.springframework.stereotype.Component;

/**
 * Descarga un fichero de CelesTrak, una vez y sin insistir.
 *
 * <p>Su política pide parar ante cualquier respuesta que no sea 200, así que no hay reintentos ni se siguen redirecciones.
 */
@Component
class Descargador {

  /** Mayor que el fichero más grande de hoy, unos 21 MB sin comprimir. */
  private static final long MAXIMO_BYTES = 80_000_000;

  private static final Duration ESPERA = Duration.ofSeconds(120);

  /**
   * Lo recibido.
   *
   * @param bytesRed lo que ha viajado, comprimido si el servidor lo comprime
   * @param sha256 huella del contenido sin comprimir
   */
  record Recibo(String fuente, Instant momento, long bytesRed, long bytes, String sha256) {}

  static class RespuestaInesperada extends IOException {
    private static final long serialVersionUID = 1L;

    RespuestaInesperada(Fuente fuente, int codigo) {
      super("Respuesta " + codigo + " al pedir " + fuente.nombre + ". No se insiste.");
    }
  }

  private final URI servidor;
  private final HttpClient cliente =
      HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(20)).build();

  Descargador(Ajustes ajustes) throws IOException {
    servidor = ajustes.celestrak();
    boolean cifrado = "https".equals(servidor.getScheme());
    if (!cifrado && !InetAddress.getByName(servidor.getHost()).isLoopbackAddress()) {
      throw new IllegalArgumentException("Solo se descarga por HTTPS: " + servidor);
    }
  }

  /** Deja el fichero comprimido en {@code destino}, entero o no lo deja. */
  Recibo descargar(Fuente fuente, Path destino) throws IOException, InterruptedException {
    var peticion =
        HttpRequest.newBuilder(servidor.resolve(fuente.ruta))
            .header("User-Agent", "conjunction-research/0.1")
            .header("Accept-Encoding", "gzip")
            .timeout(ESPERA)
            .build();
    var respuesta = cliente.send(peticion, BodyHandlers.ofInputStream());
    try (var red = new Contador(respuesta.body())) {
      if (respuesta.statusCode() != 200) {
        throw new RespuestaInesperada(fuente, respuesta.statusCode());
      }
      boolean comprimido = "gzip".equals(respuesta.headers().firstValue("Content-Encoding").orElse(""));
      var parcial = destino.resolveSibling(destino.getFileName() + ".parcial");
      var huella = sha256();
      long bytes;
      try (var texto = new DigestInputStream(new Contador(comprimido ? new GZIPInputStream(red) : red), huella);
          var fichero = new GZIPOutputStream(Files.newOutputStream(parcial))) {
        bytes = texto.transferTo(fichero);
      }
      Files.move(parcial, destino, StandardCopyOption.ATOMIC_MOVE);
      return new Recibo(fuente.nombre, Instant.now(), red.leidos, bytes, HexFormat.of().formatHex(huella.digest()));
    }
  }

  private static MessageDigest sha256() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Cuenta lo que pasa y corta si es demasiado. */
  private static final class Contador extends FilterInputStream {
    private long leidos;

    Contador(InputStream origen) {
      super(origen);
    }

    @Override
    public int read() throws IOException {
      int b = super.read();
      if (b >= 0) {
        sumar(1);
      }
      return b;
    }

    @Override
    public int read(byte[] destino, int desde, int cuantos) throws IOException {
      int n = super.read(destino, desde, cuantos);
      if (n > 0) {
        sumar(n);
      }
      return n;
    }

    private void sumar(int n) throws IOException {
      leidos += n;
      if (leidos > MAXIMO_BYTES) {
        throw new IOException("La respuesta pasa de " + MAXIMO_BYTES + " bytes");
      }
    }
  }
}
