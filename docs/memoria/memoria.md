---
title: "Serviola"
subtitle: "Qué alertas de choque de satélites hay que mirar primero, y por qué"
author: "Carlos Fuentes Navarro"
date: "Diciembre de 2026"
papersize: a4
header-includes: |
  ```{=latex}
  % Sitio para los números de dos cifras en el índice, y menos aire entre secciones.
  \makeatletter
  \renewcommand*\l@section[2]{%
    \addpenalty\@secpenalty\addvspace{0.45em}%
    \setlength\@tempdima{2.3em}%
    \begingroup
      \parindent\z@ \rightskip\@pnumwidth \parfillskip-\@pnumwidth
      \leavevmode\bfseries \advance\leftskip\@tempdima \hskip-\leftskip
      #1\nobreak\hfil\nobreak\hb@xt@\@pnumwidth{\hss #2}\par
    \endgroup}
  \renewcommand*\l@subsection{\@dottedtocline{2}{2.3em}{2.3em}}
  \makeatother
  ```
---

# Resumen

Quien opera un satélite recibe muchos más avisos de posible choque de los que puede revisar, y casi ninguno exige moverse. Serviola los ordena por urgencia, propone descartar, vigilar o preparar una maniobra, y explica el motivo de cada propuesta.

Dos veces al día descarga las órbitas públicas de unos 30.000 objetos, busca cuáles pasarán a menos de 5 km de un satélite español en los siete días siguientes, calcula la probabilidad de choque y publica el resultado en una web. Cada propuesta queda apuntada antes de que ocurra el cruce, para poder comprobar después si acertaba.

Lo que ha salido, dicho pronto:

- **El cribado propio encuentra lo mismo que la lista pública de referencia** en los cruces que se pueden comparar: 1.723 de 1.723. Antes hubo que corregir un fallo que destapó esa misma comparación.
- **De 1.714 acercamientos, ninguno pide preparar una maniobra.** Es la pasada del 30 de diciembre de 2026 a las 05:28 UTC. Seis horas antes sí lo pedía uno, y bajó con datos más recientes.
- **Con avisos reales de la ESA, los modelos propios no demuestran predecir mejor** que fijarse en el último aviso. La bandeja no los usa.
- **Con los datos públicos, sí se adivina mejor qué cruces acabarán cerca** que mirando solo la distancia: un día antes, 0,533 de precisión media frente a 0,234. Lo consigue un cálculo con el error medido de los datos, no un modelo aprendido.
- **Pesar los costes sí ahorra trabajo**, pero solo si dejar pasar una alerta grave cuesta como 300 revisiones o más.

Los datos públicos no bastan para operar satélites, y la web lo dice en cada página. Es un caso propio: no hay cliente ni relación con ningún operador.

Web: [carlosfuentesdev.github.io/serviola](https://carlosfuentesdev.github.io/serviola/). Código: [github.com/carlosfuentesdev/serviola](https://github.com/carlosfuentesdev/serviola).

# El caso

En órbita baja hay miles de satélites activos y muchos más restos. Se cruzan a unos 10 km/s. Cuando dos objetos van a pasar cerca, alguien tiene que decidir si se aparta, y apartarse gasta combustible e interrumpe el trabajo del satélite.

La dificultad está en que nadie sabe dónde estará exactamente cada objeto. Una distancia prevista de 300 m puede ser tranquila o alarmante según el error de esa previsión. Por eso no se decide por distancia, sino por **probabilidad de choque**, que combina la distancia, el error y el tamaño de los dos objetos. Un [artículo de la ESA](https://arxiv.org/abs/2008.03069) cita 1 entre 10.000 como el nivel a partir del cual maniobran muchas misiones.

Hay una trampa conocida: si los datos son muy malos, la probabilidad también sale baja. Una probabilidad baja por falta de información no tranquiliza, y Serviola la separa de las demás en un grupo propio: «Aún no se puede saber».

# Los datos

| Fuente | Qué aporta | Cómo se usa |
|---|---|---|
| [CelesTrak](https://celestrak.org), órbitas y catálogo | Órbitas de satélites, cohetes y restos | Una descarga por pasada, sin reintentos |
| [SOCRATES](https://celestrak.org/SOCRATES/) | Lista pública de acercamientos | Solo para examinar el cribado |
| [GCAT](https://planet4589.org/space/gcat), de J. McDowell | Tamaño de los objetos | Como mucho una vez por semana, y solo si ha cambiado |
| [ESA, Collision Avoidance Challenge](https://zenodo.org/records/4463683) | 162.634 avisos reales de 13.154 acercamientos, de 2015 a 2019 | Medir si se puede predecir |
| [celestrak-historical](https://github.com/jtmiclat/celestrak-historical) | Fotos antiguas del catálogo | Medir cuánto se equivocan los datos |

El repositorio no incluye los ficheros de CelesTrak: solo publica resultados propios.

Los avisos de la ESA traen el error de cada previsión. Los datos públicos no lo traen, y hay que estimarlo comparando lo que decía un dato con lo que dijo otro más nuevo. Son dos mundos distintos, y por eso el proyecto tiene **dos carriles que no se mezclan**: comparten el cálculo de la probabilidad, pero no parámetros ni cifras de acierto.

# Arquitectura

| Pieza | Tecnología | Qué hace |
|---|---|---|
| Núcleo | Java 25 y Orekit | Órbitas, cribado, probabilidad y maniobras. Sin Spring |
| Proceso | Spring Boot 4, Spring Batch y PostgreSQL 18 | La pasada: descargar, comprobar, cribar, examinar y publicar |
| Evaluación | Python 3.14 y scikit-learn | Los modelos con los avisos de la ESA y el examen con fechas pasadas |
| Web | Angular 22, estática | La bandeja y la repetición de casos |
| Globo | CesiumJS, en una página aparte | Cada cruce en tres dimensiones |

Todo funciona en GitHub Actions y GitHub Pages, sin coste. No hay ningún servidor encendido: PostgreSQL nace en cada pasada, carga la historia y muere al acabar.

## Por qué una base de datos si la web es estática

CelesTrak pide que cada fichero se descargue una sola vez por actualización. Spring Batch apunta qué paso terminó, así que una pasada cortada sigue por donde iba con lo ya descargado. Se ha comprobado matando el proceso a propósito y retomándolo en otra ejecución.

La otra razón es la historia. Cada predicción se guarda con la versión del método en la rama [`bitacora`](https://github.com/carlosfuentesdev/serviola/tree/bitacora), a la que solo se puede añadir. Comparar lo dicho con lo ocurrido son consultas entre fechas, y para eso SQL es la herramienta natural.

# El cribado

Comparar todos los satélites españoles con todo el catálogo son más de un millón y medio de parejas. Primero se descartan las que no coinciden en altura en toda la semana, y quedan unas 320.000. Con el resto se avanza de minuto en minuto y, donde dos objetos se acercan, se afina hasta encontrar el momento exacto. Siete días se revisan en torno a un minuto.

SOCRATES sirve de examen, con una condición: solo se comparan los cruces en los que los dos objetos tenían los mismos datos aquí y allí. Los demás no dicen nada del método.

| Horizonte | Cruces en SOCRATES | Comparables | Encontrados | De más |
|---|---:|---:|---:|---:|
| 24 horas | 287 | 285 | 285 | 0 |
| 72 horas | 830 | 823 | 823 | 2 |
| 7 días | 1.759 | 1.723 | 1.723 | 2 |

Son los datos del 30 de diciembre de 2026 a las 05:28 UTC. Los dos que sobran son con objetos de órbita alargada, y no se sabe por qué SOCRATES no los da. La web enseña la tabla de cada pasada.

## El fallo que destapó el examen

El primer día solo se podían comparar 46 cruces, y salieron los 46. Parecía suficiente. Al día siguiente ya eran 1.723, y **faltaban dos**.

Eran la misma pareja en dos vueltas seguidas: un satélite español y un Starlink que estaba cayendo unos 6 km al día. El Starlink empezaba la semana unos 36 km por encima, así que el filtro de altura descartaba la pareja sin mirarla. Seis días después habría bajado lo bastante para cruzarse.

El resto del cálculo estaba bien. Sin ese filtro, los dos cruces salen a 3,212 y 2,119 km, justo lo que dice SOCRATES. Ahora el filtro cuenta las alturas que cada objeto recorre durante toda la semana, y una prueba reproduce el caso. No perder a los que caen cuesta mirar un 30 % más de parejas.

# La propuesta

- **Preparar una maniobra**, si la probabilidad llega a 1 entre 10.000.
- **Vigilar**, si pasa de 1 entre un millón, si en el peor caso llegaría a 1 entre 10.000 o si los datos son demasiado malos para saberlo.
- **Descartar** el resto.

El peor caso es la mayor probabilidad que saldría si el error de los datos fuera otro. Cada alerta enseña sus motivos, y cada cifra lleva una frase que explica qué es.

## El tamaño importa más de lo que parece

La probabilidad va con el cuadrado del tamaño. La primera versión suponía 5 m de radio para cualquier satélite sin dato de radar, y las dos primeras maniobras propuestas dependían de esa suposición. Una revisión lo detectó, y la segunda versión toma el tamaño de GCAT cuando lo da. Una de las dos bajó de 1 entre 7.400 a 1 entre 34.000 y pasó a vigilarse. Otra pareja que se estaba vigilando subió de 1 entre 12.000 a 1 entre 5.500. Los cruces por encima de 1 entre un millón bajaron de 181 a 92. Entre una medida y otra pasaron siete horas, así que parte del cambio es de los propios datos.

La ficha dice de dónde sale cada tamaño, y la fila avisa si una maniobra depende de uno supuesto.

## Una propuesta que cambió en dos horas

La pareja que subió a 1 entre 5.500 era LUR-1 con STARLINK-35845, y con eso la bandeja proponía preparar una maniobra. Dos horas después había un dato más reciente del Starlink:

| Pasada (UTC) | Distancia | Probabilidad | Propuesta |
|---|---:|---:|---|
| 29 dic, 23:20 | 190 m | 1 entre 5.500 | Preparar una maniobra |
| 30 dic, 01:24 | 2,3 km | 1 entre 14.000 | Vigilar |

La distancia cambió solo por ese dato. En la probabilidad influyó también que, entre una pasada y otra, el error de los datos pasó de medirse con seis fotos del catálogo a hacerlo con una diaria. Son datos públicos, y no dicen nada de lo que hiciera o tuviera que hacer su operador. Las dos previsiones siguen en el registro, cada una con la versión de su método.

## La maniobra simulada

Para las alertas más graves se prueban impulsos de 1 a 50 cm/s en distintos momentos, dejando al menos tres horas para prepararlos. Se elige el más pequeño que baja la probabilidad, y la órbita nueva **se vuelve a cribar contra todo el catálogo**, porque apartarse de un objeto puede acercar a otro. Es una simulación: muchos satélites pequeños no llevan motor.

# ¿Se puede predecir qué alertas acabarán mal?

La pregunta es útil: si dos días antes se supiera qué alertas van a crecer, se revisarían menos. Se ha medido con los avisos reales de la ESA y con las condiciones de fracaso escritas antes de empezar.

De 8.293 acercamientos evaluables, solo 66 acabaron siendo graves. Se compara la línea base, que supone que el riesgo no cambiará, con un modelo físico y otro de árboles potenciados. Cada predicción es de un modelo que no había visto ni ese acercamiento ni los de la misma misión con un objeto en una órbita casi igual.

| Modelo | Precisión media | Mejora | Margen del 95 % |
|---|---:|---:|---:|
| Línea base | 0,179 | | |
| Modelo físico | 0,207 | 0,028 | de -0,018 a 0,080 |
| Árboles potenciados | 0,218 | 0,039 | de -0,027 a 0,116 |

**Ninguno demuestra una mejora**, porque el margen incluye el cero. En la prueba oficial de la ESA, mirada con la configuración ya cerrada, tampoco: con la puntuación del reto, donde menos es mejor, la línea base saca 0,694, el modelo físico 0,980 y los árboles 2,210.

## Lo que no salió bien

- **La predicción**, como se acaba de ver.
- **Los intervalos del 90 %** del modelo físico: contienen el 98,5 % de los casos. Son demasiado anchos y no se usan.
- **La fórmula corta de la probabilidad.** Coincidía con la ESA en el 89,6 % de los avisos graves, y el mínimo fijado era el 90 %. Falla con objetos grandes. Con la integral exacta, que es la que usa la bandeja, sube al 92,0 %. La mayoría de los que siguen lejos se desvía lo mismo en todos los avisos del mismo acercamiento, lo que apunta a un tamaño distinto del publicado.
- **LightGBM.** El modelo de árboles era de esa librería, pero su última versión tenía un aviso de seguridad sin corregir. Se cambió por el de scikit-learn antes de mirar la prueba oficial, y las cifras de los dos están en el repositorio.

Un aviso de honestidad: en una exploración anterior al proyecto ya se había mirado esa prueba oficial. Desde entonces todo se decidió con validación cruzada, y con la configuración definitiva se miró una sola vez.

## Decidir con costes

Revisar una alerta cuesta trabajo, y dejar pasar una grave cuesta mucho más. Si esa diferencia es de 300 veces o más, decidir según el coste esperado ahorra: de 724 a 297 revisiones por cada mil alertas, frente a usar un nivel fijo. Por debajo de 300 no se demuestra ningún ahorro.

Esperar también ahorra. Para conservar nueve de cada diez alertas graves, a cinco días hay que revisar el 29,4 %; a dos días, el 7,5 %.

# ¿Y con los datos públicos?

Las órbitas públicas no dicen cuánto se equivocan. Para medirlo se han usado 170 fotos diarias del catálogo, del 12 de julio al 27 de diciembre de 2026, guardadas por otro proyecto: se compara dónde situaba una foto a cada satélite con dónde lo situó otra posterior. El error se mide con los cuatro primeros meses, y el examen de más abajo se hace con las seis semanas siguientes.

| Días después | Starlink, en altura | Starlink, a lo largo | Los demás, en altura | Los demás, a lo largo |
|---:|---:|---:|---:|---:|
| 1 | 0,30 km | 14,5 km | 0,08 km | 0,7 km |
| 3 | 0,90 km | 76,4 km | 0,23 km | 3,6 km |
| 6,6 | 9,41 km | 339 km | 0,52 km | 19 km |

Es el error que no supera el 68 % de los casos. En altura se acierta mucho más que a lo largo de la órbita, y los Starlink, que maniobran solos, se sitúan mucho peor.

Con ese error se ha reconstruido lo que se habría dicho de cada cruce uno y tres días antes. Acierta quien pone delante los que acaban a menos de 1 km. Se aprende con las primeras fechas y se mide con 13.381 cruces posteriores.

| Orden | Precisión media, un día antes | Tres días antes |
|---|---:|---:|
| La distancia prevista no cambia | 0,234 | 0,113 |
| Probabilidad de choque, como en la bandeja | 0,125 | 0,102 |
| La misma, sin contar el tamaño | 0,388 | 0,306 |
| Probabilidad de acabar a menos de 1 km | 0,533 | 0,289 |
| Árboles potenciados | 0,492 | 0,307 |

- **El cálculo con el error medido gana a la distancia** en los dos plazos, con el margen del 95 % fuera del cero. Y sus porcentajes se cumplen: de los cruces a los que daba en torno al 60 % un día antes, acabó cerca el 59 %.
- **Los árboles no le ganan**, así que se descartan. Es más fácil explicar una fórmula que un modelo aprendido.
- **La probabilidad de choque queda por debajo de la distancia.** La causa es el tamaño: un satélite grande tiene más riesgo de choque, pero no por eso pasa más cerca, que es lo que este examen mide.

**Aquí no se siguió lo pactado.** Se había fijado que, si ese orden no mejoraba a la distancia, la bandeja pasaría a ordenar por el peor caso, y ese sale todavía peor: 0,075 un día antes. La bandeja sigue ordenando por probabilidad de choque, porque para decidir el tamaño sí cuenta. Ese orden no se puede comprobar con datos públicos: no hay choques con los que compararlo. Por eso cada ficha enseña también la probabilidad de acabar a menos de 1 km, que es la que sí se ha comprobado.

# La web

La portada responde en unos segundos a dos preguntas: cuántos acercamientos hay y cuántos piden algo. Cada acercamiento es un punto, así que los pocos urgentes se ven entre los muchos descartados sin ninguna escala que engañe. Al lado, el cruce más urgente sobre la Tierra.

![La portada, con la pasada del 30 de diciembre de 2026 a las 05:28 UTC](bandeja.png){width=62%}

Debajo, un resumen para quien llega sin saber nada, y la bandeja. Los tres grupos se distinguen por la figura y por el peso, no solo por el color. Cada alerta se abre con su motivo, un dibujo del plano del cruce, sus cifras, la maniobra simulada y el camino de los dos objetos.

El globo de la portada se dibuja con unos 3.100 puntos de tierra firme y 3 kB de código, y se carga después del texto. El completo, con CesiumJS y el mapa, pesa cerca de un megabyte y va en una página aparte. Medido con la misma red simulada, un móvil lento enseña el titular en 1,45 segundos, frente a 1,40 antes de añadir el globo, y la portada entera pesa 216 kB en lugar de 164.

También hay 24 acercamientos reales de la ESA para decidir uno mismo y ver después cómo acabaron.

Se comprueba en cada cambio con pruebas de navegador en escritorio y móvil, un análisis de accesibilidad en claro y oscuro, y una política de seguridad estricta que hace fallar la prueba ante cualquier infracción.

# Calidad y seguridad

- Las pruebas de Java, Python y web se ejecutan en cada cambio, y nada llega a la rama principal sin pasarlas.
- El proceso se prueba entero contra un PostgreSQL real: se le corta a mitad, se le dan respuestas de error y ficheros estropeados.
- No hay claves en el proyecto. Las acciones van fijadas por su huella, y la única tarea que escribe en el repositorio no ejecuta código del proyecto.
- Si una descarga falla, la web sigue con los datos anteriores y dice su edad. A los cuatro días retira la bandeja, porque las alertas caducan.

# Límites

- **No sirve para operar satélites.** Los datos públicos se equivocan entre cientos de metros y muchos kilómetros.
- «Lo que pasó» nunca es un choque: es la última estimación antes del cruce.
- Los satélites de Starlink maniobran solos y los datos públicos los sitúan mal. Muchas alertas con ellos se resuelven sin que nadie haga nada.
- Quedan fuera los geoestacionarios, que se cruzan demasiado despacio para este cálculo.
- El tamaño de muchos objetos es estimado o supuesto, y se toman como esferas.
- El error de los datos solo se ha medido en satélites activos. Para restos y cohetes se supone el mismo.
- Los avisos de la ESA son anteriores a las grandes constelaciones.

# Qué haría con más tiempo

- Dejar que el registro crezca unos meses y publicar cuánto acierta la bandeja con cada antelación.
- Usar las trayectorias que publica SpaceX de sus Starlink, que son los que peor sitúan los datos públicos. Se dejaron fuera porque piden otro lector y otro examen.
- Ampliar la bandeja a los satélites de otros países.
