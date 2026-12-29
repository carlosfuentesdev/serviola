# Plan: bandeja de alertas de choque de satélites

Escrito y revisado el 29 de diciembre de 2026, antes del primer código. Los criterios de fracaso del apartado 6.6 quedaron fijados aquí.

Las cifras marcadas con **[medido]** salen de una exploración previa con scripts de usar y tirar, que no están en el repo. Las definitivas
se vuelven a medir con el código del proyecto. Lo demás es diseño, y así se dice.

## 1. En una página

Quien opera un satélite recibe muchos más avisos de posible choque de los que puede revisar, y casi ninguno exige moverse.
Serviola los ordena, propone **descartar, vigilar o preparar una maniobra**, y explica por qué.

**Ninguna de las cuatro comprobaciones tumba la idea.** Sí cambian el diseño:

1. **El cribado propio funciona.** De los 212 acercamientos que SOCRATES daba en 24 horas, 171 eran comparables, porque partían de los mismos
   datos. Los encontramos todos, con menos de 2 metros de diferencia, y no nos salió ninguno de más. **[medido]**
2. **La probabilidad de choque se puede validar con casos reales.** Los avisos de la ESA traen todo lo necesario para
   recalcularla: el 93 % de los de riesgo alto coincide con la cifra de la ESA. **[medido]**
3. **Superar la línea base de la ESA es tan difícil como avisa el artículo.** Mi mejor prueba la mejora un poco, pero dentro
   del margen de error. Puede acabar en «no la superamos», y se publicaría así. **[medido]**
4. **El modelo de la ESA no se aplica a los datos diarios.** Son dos carriles que comparten cálculo pero se miden por separado
   (apartado 3.3).
5. **Los datos públicos fallan mucho con Starlink**, que está en la mitad de las alertas españolas: a tres días, su error típico
   ronda los 65 km, para alertas de menos de 5 km. SpaceX publica sus propias trayectorias con incertidumbre, y eso
   permite corregirlo. **[medido]**

## 2. A quién le sirve y qué ve

**A quién.** A un equipo pequeño que opera uno o varios satélites y no tiene departamento de vigilancia espacial. También a
cualquiera que quiera entender cómo se decide con información incompleta. Es un caso propio con datos públicos: no hay cliente.

**Qué ve cada día.** Tres vistas:

- **Hoy.** Las alertas de los satélites españoles, ordenadas por urgencia. Arriba, cuántas hay y cuántas quedan por mirar.
- **Repetición.** Alertas reales y anónimas de la ESA. Ves lo que se sabía dos días antes, decides, y luego ves qué pasó y qué
  propuso el sistema.
- **¿Acierta?** La evaluación completa, con lo que no funciona.

Cada alerta abre una ficha con la propuesta, sus razones, cómo ha cambiado y un dibujo del cruce. El globo 3D es un botón
de esa ficha. Cada término técnico se explica en una frase. Lo que decida el visitante se guarda solo en su navegador.

### Una alerta completa, con datos reales de hoy

LUR-1 (español) y STARLINK-5125, 30 de diciembre, 14:12:32 UTC. Se cruzan a 13,8 km/s. Es la alerta española con mayor
probabilidad máxima en SOCRATES: 4,8 entre 10.000. **[medido]**

| Datos públicos del | Antelación | Distancia mínima | Con la trayectoria publicada por SpaceX |
|---|---:|---:|---:|
| 22 dic | 8,9 días | 24,66 km | 12,45 km |
| 24 dic | 6,6 días | 4,37 km | 6,47 km |
| 26 dic | 4,9 días | 7,03 km | 0,80 km |
| 27 dic | 3,7 días | 2,14 km | 1,72 km |
| 28 dic | 2,7 días | **0,38 km** (igual que SOCRATES) | 0,60 km |
| 29 dic, 07:25 | 1,7 días | 1,70 km | 0,97 km |
| 29 dic, 15:30 | 1,4 días | 1,10 km | 0,66 km |

La última columna usa siempre la trayectoria de SpaceX del 29 de diciembre: sirve para ver el error, no es lo que se sabía cada día.

Así se leería la ficha:

> **Vigilar.** Pasarán a unos 660 m. Casi toda la incertidumbre está a lo largo de la órbita; en altura los separan 330 m, unas
> cuatro veces el error habitual a un día.
>
> - Probabilidad estimada: de 6 entre 100 millones a 2 entre 100.000, según el error de los datos de LUR-1 y el tamaño supuesto.
> - En el peor caso razonable: 4 entre 100.000. Muchas misiones en órbita baja maniobran a partir de 1 entre 10.000.
> - Por qué no se descarta: hace un día los datos públicos daban 380 m.
> - Qué la haría subir: que baje la separación en altura.

Es una estimación con datos públicos y un tamaño conjunto supuesto de 5 a 10 m. El operador tiene datos mejores.
El umbral de 1 entre 10.000 es el que cita el artículo de la ESA (ver Fuentes).

## 3. Las cuatro comprobaciones

### 3.1 Acceso a CelesTrak: viable, con una precaución

- **GitHub Actions no está bloqueado.** No puedo lanzar una prueba propia sin repo, así que he mirado los registros públicos de otros:
  uno que descarga el catálogo activo dos veces al día acertó en **456 de 478** ejecuciones desde abril (95,4 %). En los fallos que
  abrí de otros repos hay esperas agotadas y algún error del servidor. **[medido]**
- **Riesgo real:** desde marzo aplica «una descarga por actualización y por IP» a los grupos más grandes, y las máquinas de GitHub
  comparten IP. Puede llegar un 403 por culpa de otro.
- **La política exige parar** ante cualquier respuesta que no sea 200. No habrá reintentos automáticos: se sigue con la foto anterior,
  se avisa y se prueba en la pasada siguiente.
- **GitHub retrasa y se salta tareas programadas.** En ese repo, las 30 últimas llegaron entre 3 y 10 horas tarde, y en 30 días solo se
  ejecutaron 47 de 60. **[medido]** Por eso habrá seis disparos al día, y cada uno termina sin descargar nada si los datos tienen menos de 10 horas.
- **Volver a publicar:** sigue sin haber condiciones escritas. Se publican solo resultados propios. Los datos en bruto no van al repo,
  a las releases ni a la web; quedan en la caché de Actions, que no es secreta pero tampoco una publicación.
- **El catálogo completo no se ofrece en un solo fichero.** Con tres consultas documentadas (activos, `NAME=DEB`, `NAME=R/B`) se
  juntan 29.545 objetos y se cubre el **98 %** de los avisos españoles de SOCRATES. Faltan sobre todo satélites inactivos. **[medido]**

**Lo que viene: TraCSS**, el servicio público de Estados Unidos. Su documentación promete el catálogo completo, masa y tamaño, y trayectorias de
operadores con incertidumbre, todo CC0 y sin cuenta. Hoy su API responde «OK» y ningún dato; una sonda ajena desde Actions obtuvo lo mismo.
La descarga irá detrás de una interfaz para cambiar de fuente cuando funcione.

### 3.2 Números de seis cifras: resuelto

- El SATCAT ya llega al 101844 y tiene 1.795 objetos por encima de 100000. Nueve de los 59 satélites españoles activos están ahí. **[medido]**
- Se usará el CSV de CelesTrak. Orekit 14.0 no lee ese CSV, pero su clase `TLE` se construye con los campos sueltos y solo genera las
  líneas de texto si se piden. Leído en su código fuente; falta ejecutarlo.
- Las derivadas del movimiento medio llevan en el CSV la misma escala que en el TLE. **[medido]** El cálculo de la órbita no las usa, pero una
  prueba vigilará la conversión.

### 3.3 El modelo y los datos diarios no hablan el mismo idioma: dos carriles

Es el mayor riesgo científico. La solución es **no trasladar el modelo**:

| | Carril «avisos reales» | Carril «hoy» |
|---|---|---|
| Datos | ESA, 2015–2019 | CelesTrak, y SpaceX donde se pueda |
| Incertidumbre | La que trae cada aviso | Estimada por nosotros |
| Qué es «acertar» | El riesgo del último aviso | Nuestra última estimación antes del cruce |
| Para qué sirve | Medir si predecir y decidir funciona | Mostrarlo vivo y medirlo día a día |

- **Comparten** el cálculo de la probabilidad, el modelo físico y la forma de decidir. **No comparten** parámetros aprendidos ni cifras de acierto.
- **La incertidumbre pública se mide**, comparando lo que decía una foto vieja con la nueva. A lo largo de la órbita (error típico en km): **[medido]**

| Antelación | Españoles | Starlink |
|---|---:|---:|
| 1 día | 0,4 | 7,7 |
| 2 días | 1,6 | 17 |
| 3 días | 1,2 | 66 |
| 4–5 días | 7,0 | 98 |
| 6–8 días | 13,8 | 161 |

  Son pocas fotos (entre 38 y 49 comparaciones por casilla en los españoles): sirven para diseñar, no para publicar.
- **Hay histórico para no empezar de cero.** El repo público `jtmiclat/celestrak-historical` (código MIT) guarda unas 1.000 fotos del catálogo activo
  desde julio de 2025. Permite reconstruir cómo evolucionaron miles de alertas, con entrenamiento y prueba separados por fecha. Es donde un modelo aprendido puede ganar de verdad.
  Límites: solo satélites activos y de cinco cifras. Se leerá una vez, en una versión fija, y no se volverá a publicar.
- **Un experimento lo dejará claro:** aplicar el modelo de la ESA a los datos públicos y publicar cuánto empeora.

### 3.4 Licencias

| Pieza | Condiciones | Uso |
|---|---|---|
| Avisos de la ESA (Zenodo 4463683) | CC BY 4.0 | Se pueden mostrar citando la fuente |
| CelesTrak: catálogo, SATCAT y SOCRATES | Sin licencia escrita; política de uso | Solo resultados propios |
| Trayectorias de Starlink | Públicas; no encontré condiciones | Solo resultados propios, y como mejora prescindible |
| TraCSS | CC0 según su política | Cuando dé datos |
| Orekit 14.0 | Apache 2.0 | Cálculo orbital |
| CesiumJS (`@cesium/engine` 26.7) | Apache 2.0 | Globo sin cuenta ni token |
| Textura Natural Earth II | Dominio público | Va dentro del paquete (0,95 MB) |

Una revisión automática de licencias entrará en el CI. Orekit no necesita datos de terceros: los segundos intercalares van en el código.

## 4. Cifras españolas, rehechas con el código de país

Del SATCAT y el SOCRATES del 29/12/2026. **[medido]**

| | Por nombre (antes) | Por país (`SPN`) |
|---|---:|---:|
| Satélites activos | no contado | 59 (49 en órbita baja, 10 geoestacionarios) |
| Acercamientos a menos de 5 km en 7 días | 867 | **1.722** |
| A menos de 1 km | 32 | 42 |
| Probabilidad máxima mayor que 1 entre 10.000 | 20 | 21 |

- 884 de los 1.722 (51 %) son con un Starlink. Un solo satélite, FOSSASAT-2E20, acumula 375.
- Los geoestacionarios no aparecen en SOCRATES. Quedan fuera: se cruzan muy despacio y este cálculo no les sirve.
- Las alertas cambian deprisa. Con datos medio día más nuevos, de las 272 de un día solo la mitad seguía por debajo de 5 km.

## 5. Decisiones, con sus alternativas

| Decisión | Elijo | Descarto | Por qué |
|---|---|---|---|
| Origen de las alertas | Cribado propio, con SOCRATES de examen | Copiar SOCRATES | No da la geometría, y hace falta para la incertidumbre y las maniobras |
| Método de cribado | Filtro por altura, pasos de 60 s y ajuste fino | Detector de eventos de Orekit por pareja | Son unas 240.000 parejas. El detector se queda como comprobación en una muestra |
| Catálogo | Tres consultas de CelesTrak | Space-Track | Exige cuenta y limita la redistribución |
| Probabilidad | Los métodos de Orekit, más el peor caso de Alfano | Un único método | Si discrepan, la ficha lo dice |
| Predicción | Regla simple, modelo físico y LightGBM, en los dos carriles; se queda el que gane | LightGBM directo | Con los 66 casos positivos de la ESA se sobreajusta; con miles de alertas públicas puede ganar |
| Decisión | Costes relativos con un mando para moverlos | Euros por error | No hay fuente pública para esos importes |
| Explicación | Reglas sobre los números del cálculo | Un modelo de lenguaje | Tiene que ser exacta y repetible |
| Web | Angular estático en GitHub Pages | Servidor | No hay dónde alojarlo gratis, ni hace falta |
| Vista por defecto | Dibujo 2D del cruce; globo a petición | Globo de entrada | El dibujo explica mejor el riesgo y funciona en el móvil |

### ¿Hacen falta Spring Boot y PostgreSQL si la web es estática?

**No como servidor.** Se quitan la API y cualquier cosa encendida. **Sí como proceso por lotes**, por razones concretas:

- **Reanudar sin volver a descargar.** CelesTrak prohíbe repetir descargas. Spring Batch sabe qué paso terminó, así que un fallo a mitad se retoma
  con los datos ya bajados.
- **Una historia que no se contradice.** PostgreSQL puede impedir que existan dos versiones vigentes de la misma alerta. Con ficheros habría
  que programarlo y confiar. La historia vive en el repo, solo añadiendo; la base se rellena desde ahí en cada pasada.
- **Contrastar lo dicho con lo ocurrido** son consultas entre fechas, el terreno natural de SQL.

PostgreSQL arranca dentro de cada ejecución, carga la historia y muere al acabar. **Coste:** un contenedor y una carga cada vez.
**Condiciones de salida:** si cargar un año de historia pasa de 60 segundos, o si no se demuestra que una pasada cortada a medias sigue sin
volver a descargar, se simplifica.
ONNX Runtime entra solo si un modelo aprendido gana; el modelo físico es Java y no lo necesita.

## 6. Método científico

### 6.1 Cribado

Referencia: SOCRATES. Su fichero dice la antigüedad de los datos de cada objeto, y eso permite comparar solo lo comparable.
Se miden las dos mitades: lo que se nos escapa y lo que damos de más. Siempre con el denominador a la vista.

Prueba sobre 24 horas y los satélites españoles que estaban en nuestra foto: **[medido]**

| | Acercamientos |
|---|---:|
| Los que da SOCRATES | 212 |
| Comparables: los dos objetos con los mismos datos | 171 |
| De esos, los que encontramos | 171 |
| Los nuestros, comparables | 171 |
| De esos, los que SOCRATES no da | 0 |

Los otros 41 usan datos de otra hora y no dicen nada del método. Diferencia mediana de 0,4 m y máxima de 1,8 m; 0,0015 s en el instante.

### 6.2 Probabilidad de choque

- **Casos reales:** recalcular los avisos de la ESA. En una muestra de 4.000, el 91,8 % queda a menos de 0,05 en escala logarítmica, y el 93,1 % entre los de
  riesgo superior a 1 en un millón. **[medido]** Hay que explicar el resto.
- **Casos publicados** en la literatura, y comparación entre métodos.

### 6.3 Predicción del riesgo final

**Datos.** 13.154 eventos de entrenamiento y 2.167 de prueba. Solo se usa lo conocido dos días antes.

**Línea base.** «El riesgo final será el del último aviso». Reproduce la del artículo: 0,694 en la métrica de la competición. **[medido]**

**Modelo físico.** Al acercarse el cruce, la incertidumbre encoge. Se sortean miles de posiciones futuras compatibles con lo que se sabe hoy y se
calcula en cuántas el riesgo acaba siendo alto. No aprende de los pocos casos positivos, solo de cómo encoge la incertidumbre, y da un
intervalo de forma natural.

| Prueba rápida **[medido]** | Precisión media (PR-AUC) | Diferencia con la línea base, 95 % |
|---|---:|---:|
| Línea base | 0,662 | |
| Modelo físico | 0,692 | de −0,013 a +0,076 |
| LightGBM | 0,682 | de −0,060 a +0,097 |

**Ninguno demuestra mejora.** Además, en la métrica de la competición, donde menos es mejor, LightGBM quedó por detrás (0,795). Y las
incertidumbres de los avisos se quedan cortas: unos pocos saltos muy grandes hacen que el error real sea entre 1,7 y 2,1 veces el anunciado.

**Contra las fugas y el autoengaño:**

- La partición oficial es peculiar: 6,9 % de casos graves en la prueba y 0,8 % en los eventos comparables del entrenamiento. Se
  informará de las dos situaciones.
- Los datos no llevan fecha, así que no cabe separar por tiempo. Se agrupará por misión y por objeto parecido, para que un mismo encuentro no
  caiga en los dos lados.
- En el modelo físico, los vecinos y los ajustes salen solo de la parte de entrenamiento de cada partición. La exploración no lo hacía bien
  en su prueba sobre entrenamiento, así que la cifra del 11,2 % de más abajo es provisional.
- **Ya he mirado la prueba oficial** en esta exploración. Desde ahora se decide todo con validación cruzada y se mira **una vez más**, con la
  configuración congelada en un commit. La memoria lo contará.

**Métricas.** La de la competición (con sus dos partes), PR-AUC con intervalo, calibración, y cobertura y anchura de los intervalos.

### 6.4 Decisión

- Tres acciones con costes relativos. La pregunta: **cuántas alertas se quitan de encima y cuántas importantes se escapan**.
- Se comparan el umbral fijo, el umbral según costes y una política por pasos que valora esperar al siguiente aviso. La más compleja solo se queda si gana.
- Punto de partida: con la línea base, conservar 59 de los 66 casos graves exige revisar el 8,7 % de las alertas. El modelo físico necesitó el 11,2 %, es
  decir, ahí es peor. **[medido]**
- Una probabilidad baja porque los datos son malos **no** cuenta como segura. Esa alerta se vigila.

### 6.5 Carril «hoy»

- **Pregunta:** ¿acabará la última estimación por debajo de 1 km? Línea base: la distancia de hoy no cambia.
- **Histórico:** ajuste hasta junio de 2026 y prueba desde julio.
- **Compiten** la regla simple, el modelo físico y LightGBM, con la misma norma: solo se queda el que gane. Si gana LightGBM, se ejecuta en Java con ONNX.
- **A ciegas:** cada predicción se guarda en el repo antes del cruce, con la versión del método, y se contrasta después. Empieza en la entrega 2,
  aunque sea con la regla simple y el peor caso.

### 6.6 Qué contaría como fracaso

| Prueba | Fracaso si | Entonces |
|---|---|---|
| Cribado | Encuentra menos del 99 % con los mismos datos | No se publica como propio |
| Probabilidad | Menos del 90 % de los avisos graves de la ESA a 0,05 | No se avanza sin entender la causa |
| Predicción | El intervalo de la mejora incluye el cero | Se dice, y la web usa la línea base |
| Intervalos del 90 % | Aciertan menos del 87 % o más del 93 % | Se recalibran o se quitan |
| Decisión | No ahorra trabajo a igualdad de alertas graves perdidas | Se dice, y se usa el umbral fijo |
| Carril «hoy» | No mejora a «la distancia no cambia» | La bandeja ordena por el peor caso y lo avisa |

El fracaso en la predicción es probable. El proyecto se sostiene igual con el cribado, la validación, la decisión medida y el registro a ciegas.

## 7. Arquitectura

```mermaid
flowchart LR
  C[CelesTrak] --> D[Descarga y control]
  X[Trayectorias Starlink] --> D
  D --> K[(Caché de Actions<br>datos en bruto)]
  D --> R[Cribado<br>Java 25 + Orekit]
  R --> P[Incertidumbre<br>y probabilidad]
  P --> T[Decisión<br>y explicación]
  T --> M[Maniobra simulada]
  M -->|vuelve a cribar| R
  T --> B[(PostgreSQL efímero<br>historia de alertas)]
  M --> B
  B <--> H[(Registro en el repo<br>solo añadir)]
  B --> V[Contraste con<br>lo ocurrido]
  V --> W[Web estática<br>GitHub Pages]
  E[Avisos de la ESA] --> A[Evaluación<br>Python y Java]
  A --> W
```

| Módulo | Qué hace |
|---|---|
| `nucleo` | Órbitas, cribado, probabilidad, modelo físico, maniobra. Java sin Spring |
| `proceso` | Pasos de Spring Batch, descarga, PostgreSQL, exportación |
| `evaluacion` | Python: líneas base, LightGBM, métricas y gráficas |
| `web` | Angular 22 y globo de Cesium cargado a petición |

### Pasada (objetivo: dos al día, de seis disparos)

1. Cargar la historia del repo y la caché. Si los datos son recientes, terminar aquí. Si la pasada anterior se cortó, seguirla.
2. Descargar una vez cada fichero y comprobarlo: columnas, rangos, duplicados y número de objetos frente al anterior.
3. Cribar siete días y enlazar cada acercamiento con su alerta de ayer.
4. Estimar incertidumbre y probabilidad, decidir y explicar.
5. Simular maniobras solo en las pocas de arriba y volver a cribar la órbita nueva.
6. Contrastar las alertas cuyo cruce ya pasó.
7. Comparar con SOCRATES si hay edición nueva.
8. Exportar, publicar y añadir lo dicho hoy al registro, en la rama `bitacora`.

### Cuando algo falla

| Fallo | Qué pasa |
|---|---|
| GitHub retrasa o se salta un disparo | Lo recoge el siguiente |
| CelesTrak no responde o da 403 | Se para, sin reintentar. Se usa la foto anterior y se amplía la incertidumbre |
| Formato o recuento extraño | El fichero va a cuarentena y no se publica nada nuevo |
| Se corta a mitad | El estado y lo descargado se guardan también al fallar. La siguiente sigue desde ese paso, sin volver a descargar |
| Se pierde la caché | Solo hay datos en bruto: se descargan en la pasada siguiente. La historia está en el repo |
| Faltan las trayectorias de Starlink | Datos públicos, con su error real a la vista |
| La web lleva 36 horas sin datos nuevos | Aviso visible |
| Lleva 4 días | Se retira la bandeja, porque las alertas caducan. «Repetición» y «¿Acierta?» siguen |
| Dos pasadas seguidas mal | Se abre una incidencia, que se cierra sola al arreglarse |

### Seguridad

- Acciones fijadas por SHA e imagen de PostgreSQL por huella; permisos mínimos por tarea; Dependabot, CodeQL y búsqueda de secretos.
- Descargas solo desde una lista de servidores, con límite de tamaño y de tiempo. El fichero de la ESA se comprueba con su MD5 y con SHA-256 propio.
- CSP en la web sin conexiones a terceros. El paquete de Cesium no usa `eval` salvo en un descompresor de texturas que no se necesita.
- Los nombres de satélites se muestran siempre como texto. Los artefactos publicados llevan certificado de procedencia de GitHub.
- No hay ninguna clave en el proyecto.

## 8. El salto de complejidad

| Línea | Decisión |
|---|---|
| 1. Cribado propio | **Sí**, para los españoles. Además, un barrido de todo el catálogo contra todo, medido frente a los 184.393 acercamientos de SOCRATES |
| 2. Varios métodos e incertidumbre | **Sí**, validados con avisos reales |
| 3. Riesgo final con intervalos | **Sí**, con el modelo físico como apuesta |
| 4. Decisión con costes | **Sí** |
| 5. Maniobra simulada | **Sí**, con impulsos a lo largo de la órbita, el tipo más habitual |
| 6. Memoria del sistema | **Sí**, con histórico y registro a ciegas |
| 7. Web cuidada | **Sí**, con el dibujo 2D como vista principal |
| Nueva: trayectorias de Starlink | **Sí**, detrás de un interruptor y sin que la web dependa de ellas, para las alertas que lo merezcan. Hoy son 89 satélites en 72 horas, de unos 0,8 MB cada uno |

**Fuera:** los geoestacionarios, los tamaños de DISCOS (exige cuenta), el banco de pruebas de TraCSS (21 GB y acceso con cuenta de Google), el
aprendizaje por refuerzo (pocos datos reales para comprobarlo) y una API pública.

## 9. Riesgos, y qué los despeja

En el orden en que se probarán.

| # | Riesgo | Prueba | Estado |
|---|---|---|---|
| 1 | El cribado no coincide con SOCRATES | Mismos datos, mismo día | **Despejado** en Python; falta en Java |
| 2 | La probabilidad está mal calculada | Recalcular los avisos de la ESA | **Despejado** para una fórmula |
| 3 | No superar la línea base | Validación cruzada completa | **Probable**; previsto en 6.6 |
| 4 | CelesTrak falla desde Actions | Sonda en el primer push | Buen indicio ajeno |
| 5 | Java tarda demasiado | Medir siete días en Actions. En Python, un día tardó 26 s con un hilo | Pendiente |
| 6 | Rellenar PostgreSQL cada vez es lento, o la pasada no se reanuda | Un año simulado; cortar una pasada a medias | Pendiente |
| 7 | Cesium no funciona con la CSP, o pesa demasiado | Página mínima en Pages | Pendiente |
| 8 | La incertidumbre estimada no se cumple | Cobertura con el histórico | Pendiente |
| 9 | El histórico ajeno desaparece | Leerlo una vez, pronto | Pendiente |
| 10 | Que se lea como un consejo a operadores reales | Texto revisado antes de publicar | En cada entrega |

## 10. Entregas

Cada una deja algo utilizable.

1. **Sonda.** Repo público con CI y seguridad. Riesgos 4 a 7 medidos en Actions.
2. **Bandeja diaria.** Cribado propio, comparación con SOCRATES, registro a ciegas y web con la lista, marcada como versión en pruebas y sin indexar.
   Ya se actualiza sola.
3. **Probabilidad e incertidumbre.** Métodos validados, ficha con explicación y dibujo del cruce.
4. **Evaluación con la ESA.** Predicción, intervalos y decisión, con «¿Acierta?» y «Repetición».
5. **Memoria del sistema.** Histórico, los tres modelos del carril «hoy», contraste del registro y experimento de traslado.
6. **Maniobra simulada y trayectorias de Starlink.**
7. **Globo, móvil y accesibilidad.** Aquí aviso para la revisión de la web.
8. **Barrido completo del catálogo.** Si no sale en un tiempo razonable, se publica la medida.
9. **Memoria en PDF y paquete para el portfolio.**

Para darlo por terminado hacen falta varios días seguidos de pasadas y al menos una semana de registro a ciegas: por eso la bandeja va la segunda.

## 11. Límites que se declararán

- **No sirve para operar satélites.** Los datos públicos tienen errores de cientos de metros a muchos kilómetros.
- No es un encargo ni un consejo a ningún operador. Los satélites son de empresas e instituciones reales que tienen datos mejores.
- «Preparar maniobra» es una simulación: qué pasaría si ese satélite pudiera maniobrar. Muchos pequeños no llevan motor, y los datos públicos no lo dicen.
- Los satélites se nombran como en el catálogo, sin nombrar a sus empresas ni valorar su trabajo.
- El tamaño de los objetos es casi siempre supuesto: solo el 17 % de los satélites implicados trae sección de radar. **[medido]**
- Los Starlink maniobran solos, así que muchas alertas con ellos se resuelven sin que nadie haga nada.
- En la ESA, «lo que pasó» es el riesgo del último aviso, no un choque. En «hoy», es nuestra propia última estimación.
- Los avisos de la ESA son de 2015 a 2019, antes de las grandes constelaciones.
- El histórico público no incluye basura espacial ni objetos de seis cifras.
- Falta un 2 % de los avisos, porque el otro objeto no sale en las consultas que usamos.

## 12. Nombre

Comprobado el 29/12/2026 en GitHub, npm y PyPI.

| Nombre | Repos con ese nombre | npm y PyPI | Significado |
|---|---:|---|---|
| **Serviola** (elegido) | 0 | Libres | El marinero que hace de vigía en la proa. Conserva la idea de «Vigía» |
| **Apartadero** | 0 | Libres | El sitio donde uno se aparta para dejar pasar |
| **Librepaso** | 0 | Libres | Se entiende a la primera, con menos carácter |

Elegido: **Serviola**. Una búsqueda en la web no encontró empresas ni programas espaciales con ese nombre. También es una clase de patrulleros de la
Armada, sin ninguna relación con este proyecto. No es una búsqueda de marcas.

## 13. Pasos de Carlos

**Ninguno obligatorio.** Sin cuentas, claves ni pagos.

Opcional, y no bloquea nada: escribir a CelesTrak para preguntar por la publicación de datos derivados.

## Fuentes

- CelesTrak: [política de uso](https://celestrak.org/usage-policy.php), [formatos](https://celestrak.org/NORAD/documentation/gp-data-formats.php), [SOCRATES](https://celestrak.org/SOCRATES/).
- ESA: [datos](https://zenodo.org/records/4463683) y [artículo](https://arxiv.org/abs/2008.03069), que es la fuente del umbral de 1 entre 10.000.
- TraCSS: [política de datos](https://space.commerce.gov/wp-content/uploads/2025/08/TraCSS-Data-and-Information-Policy-and-User-Agreement-08132025-2.pdf) y [guía de la API pública](https://cms.tracss.gov/api/upload/files/248).
- Orekit 14.0: [cambios](https://www.orekit.org/site-orekit-14.0/changes.html) y código fuente en Maven Central.
- Starlink: [índice de trayectorias](https://api.starlink.com/public-files/ephemerides/MANIFEST.txt).
- Decisión por pasos: [arXiv 2508.05876](https://arxiv.org/abs/2508.05876).
- Histórico: [jtmiclat/celestrak-historical](https://github.com/jtmiclat/celestrak-historical).
