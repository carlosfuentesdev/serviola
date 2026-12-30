# Serviola

**Qué alertas de choque de satélites hay que mirar primero, y por qué.**

Quien opera un satélite recibe muchos más avisos de posible choque de los que puede revisar, y casi ninguno exige moverse.
Serviola los ordena por urgencia, propone descartar, vigilar o preparar una maniobra, y explica el motivo.

Dos veces al día criba los satélites españoles contra todo el catálogo, compara el resultado con
[SOCRATES](https://celestrak.org/SOCRATES/), la lista pública de referencia, y
[apunta lo que propone](https://github.com/carlosfuentesdev/serviola/tree/bitacora) antes de que ocurra. [Decisiones](docs/decisiones.md) cuenta por
qué es así y qué resultados contarían como fracaso.

**[Abrir la bandeja](https://carlosfuentesdev.github.io/serviola/)** · [Memoria del proyecto (PDF)](docs/memoria/memoria.pdf)

**No sirve para operar satélites.** Usa datos públicos, con errores de cientos de metros a muchos kilómetros. Es un caso propio, no el
encargo de ningún operador.

## ¿Sirve?

Con los avisos reales que publicó la ESA, [nuestros modelos no demuestran predecir mejor](docs/evaluacion/informe.md) que fijarse en el último aviso. Por eso la
bandeja no los usa.

Con los datos públicos, [examinados con catálogos de julio a diciembre de 2026](docs/hoy/informe.md), sí se adivina qué cruces acabarán a menos de 1 km mejor que mirando solo la
distancia: un día antes, 0,533 de precisión media frente a 0,234. Lo consigue un cálculo con el error medido de los datos. Un modelo aprendido no lo mejora.

## Compilar

Hace falta Java 25 y Maven.

```bash
mvn verify
```

La web, en `web/`, usa Node 24 y Angular:

```bash
npm ci && npm test && npm run build
```

## Datos

Elementos orbitales, catálogo y SOCRATES: [CelesTrak](https://celestrak.org). El repo no incluye sus ficheros, solo resultados propios.
Fotos antiguas del catálogo, para medir el error: [jtmiclat/celestrak-historical](https://github.com/jtmiclat/celestrak-historical).
Tamaño de los objetos: data from GCAT (J. McDowell, [planet4589.org/space/gcat](https://planet4589.org/space/gcat)), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/deed.es).
Cálculo orbital: [Orekit](https://www.orekit.org).

El código tiene licencia [MIT](LICENSE).

Carlos Fuentes Navarro · [portfolio.thenapply.dev](https://portfolio.thenapply.dev)
