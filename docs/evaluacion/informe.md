# Evaluación con los avisos reales de la ESA

Ejecutada el 2026-12-29 con el código `00c418f`. Se repite con `python -m serviola_evaluacion`, en `evaluacion/`.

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
| Árboles potenciados (scikit-learn) | 0,218 | de 0,151 a 0,328 | 0,039 | de -0,027 a 0,116 |

Con la puntuación del reto de la ESA:

| Modelo | Puntuación (menos es mejor) | Error | F2 | Graves detectados | Señalados |
|---|---:|---:|---:|---:|---:|
| Línea base | 0,804 | 0,330 | 0,411 | 47 de 66 | 308 |
| Modelo físico | 0,776 | 0,326 | 0,420 | 43 de 66 | 248 |
| Árboles potenciados (scikit-learn) | 0,981 | 0,399 | 0,407 | 38 de 66 | 203 |

## La prueba oficial

2.167 de sus 2.167 eventos tienen todos los datos; 150 son graves. La proporción de casos graves es mucho mayor que en el entrenamiento, así que sus cifras no se pueden comparar con las de arriba. Una exploración anterior ya la había mirado, y esta es la segunda y última vez.

**Ninguno demuestra una mejora:** el margen incluye el cero. La línea base se queda.

| Modelo | Precisión media | Margen del 95 % | Mejora sobre la línea base | Margen del 95 % |
|---|---:|---:|---:|---:|
| Línea base | 0,662 | de 0,574 a 0,742 |  |  |
| Modelo físico | 0,694 | de 0,612 a 0,769 | 0,032 | de -0,020 a 0,084 |
| Árboles potenciados (scikit-learn) | 0,649 | de 0,570 a 0,737 | -0,013 | de -0,087 a 0,064 |

Con la puntuación del reto de la ESA:

| Modelo | Puntuación (menos es mejor) | Error | F2 | Graves detectados | Señalados |
|---|---:|---:|---:|---:|---:|
| Línea base | 0,694 | 0,513 | 0,739 | 115 de 150 | 178 |
| Modelo físico | 0,980 | 0,618 | 0,631 | 93 de 150 | 137 |
| Árboles potenciados (scikit-learn) | 2,210 | 0,988 | 0,447 | 61 de 150 | 82 |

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

Árboles potenciados (scikit-learn):

| Probabilidad prevista | Eventos | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 6.936 | 0,02 % | 0,03 % |
| 0,1 a 1,0 % | 943 | 0,33 % | 1,38 % |
| 1,0 a 5,0 % | 253 | 2,27 % | 5,53 % |
| 5,0 a 15,0 % | 86 | 9,06 % | 18,60 % |
| 15,0 a 30,0 % | 35 | 22,04 % | 31,43 % |
| 30,0 a 100,0 % | 40 | 48,56 % | 25,00 % |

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
| Árboles potenciados (scikit-learn) | 8,8 % (60 de 66) | 13,1 % (63 de 66) |

Dos formas de decidir. La fija revisa lo que hoy es grave. La otra revisa si la probabilidad del modelo físico compensa el coste de equivocarse. El gasto se cuenta en revisiones por cada mil alertas.

| Perder una grave cuesta como | Fija: gasto | Fija: perdidas | Por costes: gasto | Por costes: perdidas | Ahorro, margen del 95 % |
|---|---:|---:|---:|---:|---:|
| 10 revisiones | 60,1 | 19 | 61,1 | 18 | de -3,0 a 1,5 |
| 30 revisiones | 105,9 | 19 | 105,5 | 12 | de -16,1 a 19,4 |
| 100 revisiones | 266,2 | 19 | 206,3 | 6 | de -19,0 a 150,1 |
| 300 revisiones | 724,5 | 19 | 297,5 | 2 | de 146,2 a 723,3 |
| 1.000 revisiones | 2.328,2 | 19 | 423,6 | 1 | de 957,1 a 2.927,0 |

## ¿Coincide nuestra probabilidad con la de la ESA?

Recalculada desde la posición, la velocidad y el error que trae cada aviso, con la mitad del tamaño como radio:

| Fórmula | Avisos | Cuántos | A menos de un 12 % | A menos del doble |
|---|---:|---:|---:|---:|
| Exacta | Todos | 94.571 | 84,8 % | 96,3 % |
| Exacta | Graves | 10.183 | 92,0 % | 95,6 % |
| Corta | Todos | 94.571 | 78,6 % | 94,0 % |
| Corta | Graves | 10.183 | 89,6 % | 95,3 % |

El mínimo fijado antes de medir era el 90 % de los graves a menos de un 12 %. La primera vez se midió con la fórmula corta y no llegaba. La causa es que supone objetos pequeños frente al error, y algunos no lo son. La bandeja usa la exacta. Los modelos de este informe usan la corta, corregida con la diferencia de cada aviso. De los graves que siguen lejos, el 80 % se desvía lo mismo en todos los avisos del mismo evento: apunta a que la ESA usó un tamaño distinto del que publicó.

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
