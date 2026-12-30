# Decisiones

Por qué Serviola es como es, qué se ha medido y qué contaría como un fracaso. Las cifras llevan fecha. Lo que aún no está hecho, se dice.

## La idea

Quien opera un satélite recibe muchos más avisos de posible choque de los que puede revisar, y casi ninguno exige moverse. Serviola los ordena,
propone **descartar, vigilar o preparar una maniobra**, y explica por qué.

Está pensada para un equipo pequeño sin departamento de vigilancia espacial, y para quien quiera entender cómo se decide con información
incompleta. Es un caso propio con datos públicos: no hay cliente.

## Dos carriles que no se mezclan

| | Hoy | Avisos reales de la ESA |
|---|---|---|
| Datos | CelesTrak | [Avisos anónimos de 2015 a 2019](https://zenodo.org/records/4463683), CC BY 4.0 |
| Incertidumbre | Estimada aquí | La que trae cada aviso |
| Qué es acertar | La última estimación propia antes del cruce | El riesgo del último aviso |
| Para qué sirve | Verlo vivo y medirlo día a día | Medir si predecir y decidir funciona |

Comparten el cálculo de la probabilidad y la forma de decidir. No comparten parámetros aprendidos ni cifras de acierto.

## Decisiones y alternativas

| Decisión | Elegido | Descartado | Por qué |
|---|---|---|---|
| Origen de las alertas | Cribado propio, con SOCRATES de examen | Copiar SOCRATES | No da la geometría del cruce, necesaria para la incertidumbre y las maniobras |
| Método de cribado | Filtro por las alturas de la semana, pasos de 60 s y ajuste fino | Detector de Orekit pareja a pareja | Son unas 320.000 parejas |
| Catálogo | Tres consultas de CelesTrak | Space-Track | Exige cuenta y limita la redistribución |
| Formato | CSV | Líneas TLE | El TLE no admite números de catálogo de seis cifras, y ya hay satélites españoles que los tienen |
| Probabilidad | La integral exacta de Orekit y el peor caso | La fórmula corta para objetos pequeños | Falla con objetos grandes. Las pruebas la comparan con otros dos métodos y con una suma directa |
| Explicación | Reglas sobre los números del cálculo | Un modelo de lenguaje | Tiene que ser exacta y repetible |
| Trayectorias que publica SpaceX | Fuera, de momento | Usarlas para los Starlink | Piden otro lector y otro examen, y la bandeja tenía que valer sin ellas. Es la mejora con más recorrido: los Starlink son los que peor sitúan los datos públicos |
| Web | Estática | Un servidor | No hace falta: los datos cambian dos veces al día |
| Portada | Todos los cruces a la vez, un punto por cada uno, y el más urgente sobre una Tierra dibujada aquí | CesiumJS de entrada | Se ve en segundos cuántos piden algo. La Tierra de puntos son 3 kB; Cesium, cerca de un megabyte |
| Detalle de la alerta | Dibujo plano del cruce | Solo el globo | A la escala de la Tierra parece que se tocan aunque pasen a kilómetros |

### Spring Batch y PostgreSQL, si la web es estática

No hay nada encendido entre pasadas. Se usan como proceso por lotes, por tres razones:

- **Seguir sin volver a descargar.** CelesTrak pide una sola descarga por actualización. Spring Batch sabe qué paso terminó, y una pasada cortada
  continúa con lo ya bajado.
- **Una historia que no se contradice.** La base impide que una alerta tenga dos versiones vigentes a la vez.
- **Contrastar lo dicho con lo ocurrido** son consultas entre fechas, el terreno de SQL.

PostgreSQL nace en cada pasada, carga la historia desde la rama [`bitacora`](https://github.com/carlosfuentesdev/serviola/tree/bitacora) y muere al acabar.

## Lo medido antes de construir

29 de diciembre de 2026, en GitHub Actions. Si alguna de estas pruebas hubiera salido mal, el diseño habría cambiado.

| Riesgo | Condición | Resultado |
|---|---|---|
| CelesTrak bloquea a GitHub | Las cinco descargas llegan | 5 de 5 |
| Java tarda demasiado | Siete días en pocos minutos | 31 s para 249.744 parejas entre 29.545 objetos |
| Cargar la historia es lento | Un año en menos de 60 s | 1.277.500 filas en 39 s |
| La pasada no se reanuda | Sigue sin volver a descargar | [Pasada cortada a propósito y retomada](https://github.com/carlosfuentesdev/serviola/actions/runs/52565656976) |
| El globo no cabe en una política de seguridad estricta | Ninguna infracción | Ninguna, tras quitarle los estilos en línea |

## Cribado: contra qué se compara

SOCRATES dice qué antigüedad tenían los datos de cada objeto. Solo se comparan los cruces en los que los dos objetos tenían los mismos datos aquí y
allí; los demás no dicen nada del método. Se miran las dos mitades: lo que se escapa y lo que sobra.

Pasada del 30 de diciembre de 2026 a las 03:26 UTC, repetida con los mismos datos después del arreglo que se cuenta debajo:

| Horizonte | Cruces en SOCRATES | Comparables | Encontrados | De más |
|---|---:|---:|---:|---:|
| 24 horas | 287 | 285 | 285 | 0 |
| 72 horas | 830 | 823 | 823 | 2 |
| 7 días | 1.759 | 1.723 | 1.723 | 2 |

**La primera comparación grande destapó un fallo.** El día anterior solo eran comparables 46 cruces, porque las dos fotos del catálogo eran de horas distintas, y
salieron todos. Con 1.723 faltaban dos: la misma pareja en dos vueltas seguidas, con un Starlink que estaba cayendo unos 6 km al día. El filtro comparaba las
alturas de partida, y ese satélite empezaba unos 36 km por encima. El resto del cálculo estaba bien: sin el filtro, los dos salen a las distancias que da
SOCRATES, 3,212 y 2,119 km. Ahora el filtro cuenta también las alturas que cada objeto recorre durante la semana, y una prueba reproduce el caso. Son un 30 % más
de parejas, y la semana se sigue revisando en torno a un minuto.

Los dos que sobran son cruces a 3,38 y 4,95 km con objetos de órbita alargada. No se sabe por qué SOCRATES no los da.

La web enseña esta tabla en cada pasada.

## La propuesta, versión `umbrales-3`

- **Preparar una maniobra** si la probabilidad estimada llega a 1 entre 10.000. Es el umbral que cita el
  [artículo de la ESA](https://arxiv.org/abs/2008.03069) para muchas misiones en órbita baja.
- **Vigilar** si pasa de 1 entre un millón, si el peor caso llega a 1 entre 10.000, si los objetos se cruzan muy despacio o si los datos son demasiado
  malos para saberlo. Una probabilidad baja por culpa de unos datos malos **no** cuenta como segura.
- **Descartar** el resto.

El tamaño de los objetos pesa mucho, porque la probabilidad va con el cuadrado del radio. En la primera versión, `umbrales-1`, cualquier satélite sin dato de
radar medía 5 m, y las dos primeras maniobras propuestas dependían de eso. Desde `umbrales-2` se toma el mejor dato que haya:

1. La mayor dimensión que da [GCAT](https://planet4589.org/space/gcat), el catálogo de J. McDowell, que marca las dudosas.
2. En los Starlink que GCAT aún no recoge, la de los últimos medidos.
3. La sección de radar de CelesTrak.
4. Un valor habitual: 2,5 m para un satélite y 2,1 m para un cohete, las medianas de lo que hay en órbita según GCAT el 29/12/2026, y 0,15 m para un resto.

Con un valor central, un objeto grande sin dato puede quedar por debajo del umbral de maniobra. No se pierde: para bajar de «vigilar» a «descartar» harían falta
además 100 veces menos de probabilidad y un peor caso también bajo. La bandeja dice de dónde sale cada tamaño y avisa si una maniobra depende de uno supuesto. Lo
apuntado con `umbrales-1` se queda como estaba.

La incertidumbre sale de comparar fotos viejas del catálogo con otras más nuevas. Hasta `umbrales-2` eran seis fotos. Desde `umbrales-3` es una foto diaria
entre julio y noviembre de 2026, solo de satélites activos. Para restos y cohetes no hay medida, y se supone el mismo error que en los satélites que no son
Starlink.

## Registro a ciegas

Cada predicción se guarda en la rama `bitacora` antes del cruce, con la versión del método. A esa rama solo se puede añadir. Cuando el cruce pasa, se
compara lo dicho con la última estimación. Los intentos sin datos también quedan apuntados.

## Qué contaría como fracaso

Fijado el 29 de diciembre de 2026, antes de escribir el código.

| Prueba | Fracaso si | Entonces |
|---|---|---|
| Cribado | Encuentra menos del 99 % con los mismos datos | No se publica como propio |
| Probabilidad | Menos del 90 % de los avisos graves de la ESA a 0,05 en escala logarítmica | No se avanza sin entender la causa |
| Predicción | El intervalo de la mejora incluye el cero | Se dice, y la web usa la línea base |
| Intervalos del 90 % | Aciertan menos del 87 % o más del 93 % | Se recalibran o se quitan |
| Decisión | No ahorra trabajo a igualdad de alertas graves perdidas | Se dice, y se usa el umbral fijo |
| Carril «hoy» | No mejora a «la distancia no cambia» | La bandeja ordena por el peor caso y lo avisa |

Un aviso de honestidad: en una exploración previa ya se miró la prueba oficial de la ESA. Desde entonces todo se decide con validación cruzada, y
esa prueba se mirará una vez más, con la configuración congelada en un commit.

### Cambio de modelo antes de la prueba oficial

El modelo aprendido era LightGBM. El 29/12/2026 el control de dependencias lo rechazó por un
[aviso de seguridad](https://github.com/advisories/GHSA-fhjh-xqqj-cjf5) sin versión corregida. En lugar de abrir una excepción se cambió por el modelo equivalente
de scikit-learn, `HistGradientBoostingClassifier`.

El motivo fue el aviso, no los resultados. Aun así, conviene saber que se hizo con la validación de LightGBM ya vista. La prueba oficial no se ha mirado
con ninguna de estas configuraciones.

La configuración es la misma traducida, sin ajustar nada, y las variables, los grupos y los criterios de éxito no cambian. Hay dos diferencias que no se
compensan: scikit-learn no sortea filas (LightGBM usaba el 80 % en cada árbol) y sortea las variables en cada división, no una vez por árbol.

| En validación cruzada | Precisión media | Mejora sobre la línea base (margen del 95 %) | Puntuación del reto | Hay que revisar para conservar el 90 % |
|---|---:|---:|---:|---:|
| LightGBM 4.7.0, código `a3c7145` | 0,242 | 0,063 (de -0,010 a 0,144) | 0,905 | 10,1 % |
| scikit-learn 1.10.0, código `2cacaca` | 0,218 | 0,039 (de -0,027 a 0,116) | 0,981 | 8,8 % |

Ninguna de las dos demuestra una mejora. La configuración quedó cerrada en el commit `2cacaca`, y con ella se miró la prueba oficial, una sola vez, el
29/12/2026.

### Qué ha salido

El detalle está en el [informe](evaluacion/informe.md).

| Prueba | Resultado | Consecuencia |
|---|---|---|
| Predicción | **Fracaso.** Ningún modelo demuestra mejorar la línea base, ni en validación ni en la prueba oficial. En esta última, con la puntuación del reto, quedan peor: 0,980 el físico y 2,210 los árboles, frente a 0,694 (menos es mejor) | La web se queda con la línea base |
| Intervalos del 90 % | **Fracaso.** Dentro cae el 98,5 % | No se usan |
| Probabilidad | Con la fórmula corta, el 89,6 % de los graves: no llegaba. La causa es que falla con objetos grandes. Con la exacta, el 92,0 % | La bandeja usa la exacta |
| Decisión | Pesar los costes ahorra trabajo si dejar pasar una grave cuesta como 300 revisiones o más. Por debajo no se demuestra | Se cuenta, y la bandeja sigue con umbrales fijos |
| Carril «hoy» | **Fracaso del orden que usa la bandeja.** Queda por debajo de la distancia. El cálculo con el error medido sí la mejora | **No se ha seguido lo pactado.** Se explica abajo |

Se repite en GitHub desde el flujo «Evaluación», o en `evaluacion/` con `python -m serviola_evaluacion`.

### El carril «hoy»: qué orden acierta más

Con 170 fotos diarias del catálogo, del 12 de julio al 27 de diciembre de 2026, se ha reconstruido lo que se habría dicho uno y tres días antes. El error se mide
con los cuatro primeros meses, y el examen se hace con las seis semanas siguientes, desde el 12 de noviembre.
Acierta quien pone delante los cruces que acaban a menos de 1 km. El detalle está en el [informe](hoy/informe.md).

| Orden | Precisión media, un día antes | Tres días antes |
|---|---:|---:|
| La distancia prevista no cambia (línea base) | 0,234 | 0,113 |
| Probabilidad de choque, como en la bandeja | 0,125 | 0,102 |
| La misma, sin contar el tamaño | 0,388 | 0,306 |
| Modelo físico: probabilidad de acabar a menos de 1 km | 0,533 | 0,289 |
| Árboles potenciados | 0,492 | 0,307 |

- **El error medido sirve.** Las tres últimas filas mejoran a la línea base, con el margen del 95 % fuera del cero en los dos plazos. Además, las probabilidades
  del modelo físico se cumplen: cuando dice en torno al 20 %, ocurre entre el 19 y el 20 % de las veces.
- **Los árboles no ganan al modelo físico**: -0,040 (de -0,085 a 0,008) un día antes y 0,019 (de -0,045 a 0,065) tres días antes. Se descartan.
- **La probabilidad de choque, tal como la usa la bandeja, queda por debajo de la línea base en este examen**, y un día antes con el margen fuera del cero.
  La causa es el tamaño: un satélite grande tiene más riesgo de choque, pero no por eso pasa más cerca, que es lo que aquí se mide. Al quitarlo, mejora.

**Aquí no se ha seguido lo pactado.** Antes de escribir el código se fijó que, si el orden de la bandeja no mejoraba a la distancia, se pasaría a ordenar por el
peor caso y a avisarlo. No mejora, y aun así la bandeja sigue ordenando por la probabilidad de choque. Se decidió después de ver los resultados, por dos razones:

- El peor caso sale todavía peor: 0,075 un día antes y 0,052 tres días antes.
- El examen mide qué cruces acaban cerca, y la bandeja tiene que decir cuáles son peligrosos. Para eso el tamaño cuenta, pero no hay choques con los que
  comprobarlo.

Son las cifras de la repetición del 30/12/2026, después de arreglar el filtro del cribado. Entraron 92 previsiones más, de 53.105 a 53.197. El orden no cambia, y
solo los árboles se mueven un poco: antes daban 0,486 y 0,308.

A cambio, la web dice que ese orden sale peor en el examen, y cada ficha enseña la probabilidad de acabar a menos de 1 km, que es la que sí se ha comprobado.

La primera medición se hizo con LightGBM y con casi todos los objetos del mismo tamaño, y daba 0,375 y 0,292 a la probabilidad de choque. La fila sin tamaño se
añadió después de ver que con tamaños reales bajaba.

La bandeja sigue ordenando por probabilidad de choque, porque el tamaño sí cuenta para decidir y el umbral de 1 entre 10.000 se refiere a ella. Pero ese orden no se
puede comprobar con lo que hay: haría falta saber qué acercamientos acabaron en choque. Por eso cada ficha enseña también la probabilidad de acabar a menos de 1 km,
que es la cifra que sí se ha comprobado, calculada con el mismo código.

## Cuando algo falla

| Fallo | Qué pasa |
|---|---|
| GitHub retrasa o se salta una tarea | Hay seis disparos al día para dos pasadas |
| CelesTrak no responde | No se insiste. Queda apuntado, la web sigue con los datos anteriores y dice su edad |
| Formato o recuento extraño | El fichero se aparta y no se publica nada nuevo |
| Dos pasadas seguidas mal | Se abre una incidencia, que se cierra sola al arreglarse |
| 36 horas sin datos nuevos | La web lo avisa |
| 4 días | La web retira la bandeja, porque las alertas caducan |

## Seguridad

No hay claves en el proyecto. Las acciones van fijadas por SHA y la imagen de PostgreSQL, por huella. Cada tarea tiene los permisos mínimos, y la única
que escribe en el repo no ejecuta código del proyecto. Las descargas tienen límite de tamaño y de tiempo, y no siguen redirecciones.

## Límites

- **No sirve para operar satélites.** Los datos públicos tienen errores de cientos de metros a muchos kilómetros. Quien opera un satélite tiene otros mejores.
- No es un encargo ni un consejo. Los satélites son reales y se nombran como en el catálogo público, sin valorar el trabajo de nadie.
- «Preparar una maniobra» es una simulación: qué convendría si ese satélite pudiera maniobrar. Muchos pequeños no llevan motor.
- El tamaño de muchos objetos es supuesto, y se toma como si fueran esferas: sale una probabilidad mayor que la real en los alargados.
- Los satélites de Starlink maniobran solos y los datos públicos los sitúan mal. Muchas alertas con ellos se resuelven sin que nadie haga nada.
- «Lo que pasó» nunca es un choque: es la última estimación antes del cruce.
- Quedan fuera los geoestacionarios, que se cruzan demasiado despacio para este cálculo.
- Falta en torno al 2 % de los avisos, porque el otro objeto no sale en las consultas que se usan.

## Fuentes

CelesTrak: [política de uso](https://celestrak.org/usage-policy.php), [formatos](https://celestrak.org/NORAD/documentation/gp-data-formats.php) y
[SOCRATES](https://celestrak.org/SOCRATES/). ESA: [datos](https://zenodo.org/records/4463683) y [artículo](https://arxiv.org/abs/2008.03069).
