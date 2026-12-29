# Serviola

**Qué alertas de choque de satélites hay que mirar primero, y por qué.**

Quien opera un satélite recibe muchos más avisos de posible choque de los que puede revisar, y casi ninguno exige moverse.
Serviola los ordena por urgencia, propone descartar, vigilar o preparar una maniobra, y explica el motivo.

En construcción. Dos veces al día criba los satélites españoles contra todo el catálogo, compara el resultado con
[SOCRATES](https://celestrak.org/SOCRATES/), la lista pública de referencia, y
[apunta lo que propone](https://github.com/carlosfuentesdev/serviola/tree/bitacora) antes de que ocurra. [Decisiones](docs/decisiones.md) cuenta por
qué es así y qué resultados contarían como fracaso.

**No sirve para operar satélites.** Usa datos públicos, con errores de cientos de metros a muchos kilómetros. Es un caso propio, no el
encargo de ningún operador.

## Compilar

Hace falta Java 25 y Maven.

```bash
mvn verify
```

## Datos

Elementos orbitales, catálogo y SOCRATES: [CelesTrak](https://celestrak.org). El repo no incluye sus ficheros, solo resultados propios.
Cálculo orbital: [Orekit](https://www.orekit.org).

El código tiene licencia [MIT](LICENSE).

Carlos Fuentes Navarro · [portfolio.thenapply.dev](https://portfolio.thenapply.dev)
