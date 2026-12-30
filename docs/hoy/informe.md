# Los datos públicos, medidos con su historia

Ejecutado el 2026-12-30 con el código `b337916`. Con una foto diaria del catálogo, del 2026-07-12 al 2026-12-27, se ha reconstruido qué se habría dicho de cada cruce uno y tres días antes. «Lo que pasó» es lo que decía la última foto anterior al cruce, no una medida.

- 53.105 previsiones; 49.157 sirven, porque los datos de los dos objetos se renovaron después.
- Se aprende con las 34.612 primeras y se mide con las 13.368 últimas, desde el 2026-11-12.
- Solo hay satélites activos: el histórico no trae restos ni cohetes.

## Cuánto se equivocan los datos

Diferencia típica entre lo que decía un dato y lo que dijo otro más nuevo, en kilómetros. El 68 % de los casos queda por debajo.

| Objetos | Días después | Casos | En altura | A lo largo de la órbita | De lado |
|---|---:|---:|---:|---:|---:|
| Starlink | 0,7 | 10.633 | 0,24 | 6,8 | 0,15 |
| Starlink | 1,0 | 43.042 | 0,30 | 14,5 | 0,22 |
| Starlink | 2,0 | 57.547 | 0,49 | 37,8 | 0,38 |
| Starlink | 3,0 | 55.596 | 0,90 | 76,4 | 0,56 |
| Starlink | 4,4 | 115.385 | 2,54 | 160,4 | 0,85 |
| Starlink | 6,6 | 114.370 | 9,41 | 339,0 | 1,30 |
| Los demás | 0,7 | 12.215 | 0,05 | 0,5 | 0,03 |
| Los demás | 1,0 | 43.134 | 0,08 | 0,7 | 0,05 |
| Los demás | 2,0 | 57.903 | 0,15 | 1,7 | 0,08 |
| Los demás | 3,0 | 55.976 | 0,23 | 3,6 | 0,11 |
| Los demás | 4,4 | 114.065 | 0,34 | 8,2 | 0,17 |
| Los demás | 6,6 | 113.716 | 0,52 | 19,0 | 0,25 |

## Qué forma de ordenar acierta más

Se trata de poner delante los cruces que acaban a menos de un kilómetro. «Margen» es el de la mejora sobre suponer que la distancia no cambia.

El tamaño de los objetos no influye en lo cerca que pasan, pero sí en la probabilidad de choque. Por eso se mide también sin contarlo: es una fila añadida el 30/12/2026, después de ver los resultados con tamaños reales.

### Un día antes

6.176 cruces; 101 acabaron cerca. De los 187 que lo prometían, lo hicieron 53. La distancia cambió 2,0 km de mediana.

| Orden | Precisión media | Mejora | Margen del 95 % | Hay que revisar para conservar el 90 % |
|---|---:|---:|---:|---:|
| La distancia prevista no cambia | 0,234 |  |  | 60,0 % |
| Probabilidad de choque | 0,125 | -0,109 | de -0,212 a -0,025 | 43,4 % |
| Probabilidad de choque, sin contar el tamaño | 0,388 | 0,154 | de 0,071 a 0,222 | 28,8 % |
| Peor caso | 0,075 | -0,159 | de -0,248 a -0,089 | 54,6 % |
| Modelo físico: probabilidad de acabar a menos de 1 km | 0,533 | 0,299 | de 0,214 a 0,369 | 16,1 % |
| Árboles potenciados (scikit-learn) | 0,486 | 0,252 | de 0,170 a 0,319 | 12,1 % |

Los árboles, frente al modelo físico: -0,046 (de -0,090 a 0,000).

¿Son de fiar las probabilidades? Modelo físico: probabilidad de acabar a menos de 1 km:

| Prevista | Cruces | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 3.866 | 0,0 % | 0,0 % |
| 0,1 a 1,0 % | 1.114 | 0,4 % | 0,4 % |
| 1,0 a 5,0 % | 757 | 2,4 % | 1,8 % |
| 5,0 a 15,0 % | 258 | 8,3 % | 7,4 % |
| 15,0 a 30,0 % | 113 | 21,6 % | 20,4 % |
| 30,0 a 100,0 % | 68 | 60,2 % | 58,8 % |

¿Son de fiar las probabilidades? Árboles potenciados (scikit-learn):

| Prevista | Cruces | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 4.310 | 0,0 % | 0,0 % |
| 0,1 a 1,0 % | 713 | 0,3 % | 0,4 % |
| 1,0 a 5,0 % | 618 | 2,6 % | 2,9 % |
| 5,0 a 15,0 % | 365 | 8,6 % | 5,2 % |
| 15,0 a 30,0 % | 51 | 21,6 % | 11,8 % |
| 30,0 a 100,0 % | 119 | 55,1 % | 46,2 % |

### 3 días antes

7.192 cruces; 83 acabaron cerca. De los 224 que lo prometían, lo hicieron 34. La distancia cambió 10,8 km de mediana.

| Orden | Precisión media | Mejora | Margen del 95 % | Hay que revisar para conservar el 90 % |
|---|---:|---:|---:|---:|
| La distancia prevista no cambia | 0,113 |  |  | 32,1 % |
| Probabilidad de choque | 0,102 | -0,010 | de -0,075 a 0,052 | 73,3 % |
| Probabilidad de choque, sin contar el tamaño | 0,306 | 0,193 | de 0,113 a 0,281 | 9,9 % |
| Peor caso | 0,052 | -0,061 | de -0,114 a -0,022 | 79,7 % |
| Modelo físico: probabilidad de acabar a menos de 1 km | 0,289 | 0,176 | de 0,097 a 0,265 | 12,7 % |
| Árboles potenciados (scikit-learn) | 0,308 | 0,195 | de 0,127 a 0,268 | 10,2 % |

Los árboles, frente al modelo físico: 0,019 (de -0,040 a 0,068).

¿Son de fiar las probabilidades? Modelo físico: probabilidad de acabar a menos de 1 km:

| Prevista | Cruces | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 3.044 | 0,0 % | 0,0 % |
| 0,1 a 1,0 % | 3.270 | 0,3 % | 0,2 % |
| 1,0 a 5,0 % | 417 | 2,6 % | 3,1 % |
| 5,0 a 15,0 % | 373 | 8,4 % | 9,4 % |
| 15,0 a 30,0 % | 64 | 20,8 % | 18,8 % |
| 30,0 a 100,0 % | 24 | 55,4 % | 58,3 % |

¿Son de fiar las probabilidades? Árboles potenciados (scikit-learn):

| Prevista | Cruces | Media prevista | Ocurrió |
|---|---:|---:|---:|
| 0,0 a 0,1 % | 4.874 | 0,0 % | 0,0 % |
| 0,1 a 1,0 % | 1.063 | 0,3 % | 0,1 % |
| 1,0 a 5,0 % | 802 | 2,7 % | 2,2 % |
| 5,0 a 15,0 % | 292 | 8,6 % | 9,6 % |
| 15,0 a 30,0 % | 91 | 20,8 % | 14,3 % |
| 30,0 a 100,0 % | 70 | 46,5 % | 32,9 % |

Fotos del catálogo: [jtmiclat/celestrak-historical](https://github.com/jtmiclat/celestrak-historical), con datos de CelesTrak.
