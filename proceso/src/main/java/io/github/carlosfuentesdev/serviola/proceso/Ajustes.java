package io.github.carlosfuentesdev.serviola.proceso;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración de la pasada.
 *
 * @param celestrak servidor de las descargas
 * @param gcat catálogo con el tamaño de los objetos
 * @param datos carpeta de trabajo: lo descargado y lo que se publica en la web
 * @param bitacora copia de la rama con todo lo dicho hasta ahora
 * @param minimoObjetos con menos objetos que estos, el catálogo no se da por bueno
 * @param reanudable tiempo durante el que merece la pena seguir una pasada cortada
 * @param guardarFotos tiempo que se conserva cada catálogo descargado
 * @param cortarEn paso en el que matar el proceso, para demostrar que la siguiente pasada sigue desde ahí
 */
@ConfigurationProperties("serviola")
public record Ajustes(
    URI celestrak,
    URI gcat,
    Path datos,
    Path bitacora,
    int minimoObjetos,
    Duration reanudable,
    Duration guardarFotos,
    @DefaultValue("") String cortarEn) {}
