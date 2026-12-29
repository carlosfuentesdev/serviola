# Evaluación con los avisos reales de la ESA

Ejecutada el 2026-12-29 con el código `ba4afdd`. Se repite con `python -m serviola_evaluacion`, en `evaluacion/`.

La pregunta: con lo que se sabe **dos días antes** del cruce, ¿se puede saber si el último aviso será grave (más de 1 entre un millón)?

- 162.634 avisos de 13.154 eventos. Se pueden evaluar 8.293: los que tienen un aviso dos días antes y otro en el último día.
- Solo **66** acabaron siendo graves.
- Validación cruzada en cinco partes, por grupos de la misma misión con un objeto en una órbita casi igual (5.286 grupos). Cada predicción es de un modelo que no había visto ese grupo.

## ¿Se predice mejor que repitiendo el último aviso?

**Ninguno demuestra una mejora:** el margen incluye el cero. La línea base se queda.

| Modelo | Precisión media | Margen del 95 % | Mejora sobre la línea base | Margen del 95 % |
|---|---:|---:|---:|---:|
| Línea base | 0,179 | de 0,125 a 0,265 |  |  |
| Modelo físico | 0,207 | de 0,146 a 0,307 | 0,028 | de -0,018 a 0,080 |
| LightGBM | 0,242 | de 0,163 a 0,355 | 0,063 | de -0,010 a 0,144 |

Con la puntuación del reto de la ESA:

| Modelo | Puntuación (menos es mejor) | Error | F2 | Graves detectados | Señalados |
|---|---:|---:|---:|---:|---:|
| Línea base | 0,804 | 0,330 | 0,411 | 47 de 66 | 308 |
| Modelo físico | 0,776 | 0,326 | 0,420 | 43 de 66 | 248 |
| LightGBM | 0,905 | 0,394 | 0,435 | 42 de 66 | 219 |

## ¿Son de fiar las probabilidades?

Modelo físico:

| Probabilidad prevista | Eventos | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 5.780 | 0,00 % | 0,02 % |
| 0,1 a 1,0 % | 1.402 | 0,39 % | 0,36 % |
| 1,0 a 5,0 % | 703 | 2,05 % | 1,28 % |
| 5,0 a 15,0 % | 125 | 8,73 % | 5,60 % |
| 15,0 a 30,0 % | 190 | 22,39 % | 10,00 % |
| 30,0 a 100,0 % | 93 | 38,99 % | 26,88 % |

LightGBM:

| Probabilidad prevista | Eventos | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 6.797 | 0,03 % | 0,01 % |
| 0,1 a 1,0 % | 1.035 | 0,31 % | 1,06 % |
| 1,0 a 5,0 % | 289 | 2,33 % | 5,19 % |
| 5,0 a 15,0 % | 90 | 8,70 % | 17,78 % |
| 15,0 a 30,0 % | 42 | 21,23 % | 26,19 % |
| 30,0 a 100,0 % | 40 | 47,94 % | 30,00 % |

Los intervalos del 90 % del modelo físico, sobre el riesgo final:

| Eventos | Cuántos | Dentro del intervalo | Anchura típica (en factores de diez) |
|---|---:|---:|---:|
| Todos | 8.293 | 98,5 % | 0,0 |
| Riesgo de hoy mayor que 1 entre 100 millones | 942 | 95,4 % | 5,8 |

**No valen:** antes de medir se fijó que debían acertar entre el 87 % y el 93 %. No se enseñan en ningún otro sitio.

## ¿Cuánto trabajo se ahorra?

Qué parte de las alertas hay que revisar para no perder más que una de cada diez graves, o una de cada veinte:

| Modelo | Conservando el 90 % | Conservando el 95 % |
|---|---:|---:|
| Línea base | 9,4 % (60 de 66) | 100,0 % (66 de 66) |
| Modelo físico | 12,1 % (60 de 66) | 18,4 % (63 de 66) |
| LightGBM | 10,1 % (60 de 66) | 12,7 % (63 de 66) |

Dos formas de decidir. La fija revisa lo que hoy es grave. La otra revisa si la probabilidad del modelo físico compensa el coste de equivocarse. El gasto se cuenta en revisiones por cada mil alertas.

| Perder una grave cuesta como | Fija: gasto | Fija: perdidas | Por costes: gasto | Por costes: perdidas | Ahorro, margen del 95 % |
|---|---:|---:|---:|---:|---:|
| 10 revisiones | 60,1 | 19 | 61,1 | 18 | de -3,0 a 1,5 |
| 30 revisiones | 105,9 | 19 | 105,5 | 12 | de -16,1 a 19,4 |
| 100 revisiones | 266,2 | 19 | 206,3 | 6 | de -19,0 a 150,1 |
| 300 revisiones | 724,5 | 19 | 297,5 | 2 | de 146,2 a 723,3 |
| 1.000 revisiones | 2.328,2 | 19 | 423,6 | 1 | de 957,1 a 2.927,0 |

## ¿Coincide nuestra probabilidad con la de la ESA?

Recalculada con la fórmula corta, desde la posición, la velocidad y el error que trae cada aviso, y tomando la mitad del tamaño como radio:

| Avisos | Cuántos | A menos de un 12 % | A menos del doble |
|---|---:|---:|---:|
| Todos los calculables | 94.571 | 78,6 % | 94,0 % |
| Riesgo mayor que 1 entre un millón | 10.183 | 89,6 % | 95,3 % |

## ¿Compensa esperar?

Con la línea base, sobre los 6.547 eventos que tenían aviso en los cuatro momentos, y conservando nueve de cada diez graves:

| Se decide | Hay que revisar | Graves conservadas |
|---|---:|---:|
| 5 días antes | 29,4 % | 41 de 45 |
| 4 días antes | 18,3 % | 41 de 45 |
| 3 días antes | 12,0 % | 41 de 45 |
| 2 días antes | 7,5 % | 41 de 45 |

## Límites

- «Acabar en grave» es lo que decía el último aviso, no un choque.
- Los avisos son de 2015 a 2019, antes de las grandes constelaciones.
- No llevan fecha, así que no se puede comprobar si un modelo ajustado con el pasado sirve para el futuro.
- Estas cifras no valen para la bandeja diaria, que usa datos públicos mucho peores.

Datos: [ESA, Collision Avoidance Challenge](https://zenodo.org/records/4463683), CC BY 4.0. Línea base y puntuación: [Uriot y otros](https://arxiv.org/abs/2008.03069).
