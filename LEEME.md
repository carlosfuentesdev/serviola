# Bitácora de Serviola

Todo lo que el sistema ha dicho, pasada a pasada. Solo se añade: una prueba en cada pasada y una regla del repositorio impiden cambiar lo escrito.

- `predicciones/AAAA/MM/<pasada>.csv`: una fila por acercamiento previsto a menos de 5 km, con la propuesta y sus motivos. Solo entran
  cruces que aún no habían ocurrido, así que la fecha del commit demuestra que la predicción se hizo antes. Cada fila dice con qué versión del
  método se calculó.
- `pasadas/AAAA/MM/<pasada>.json`: de dónde salieron los datos, cuánto se cribó y cómo quedó la comparación con SOCRATES.
- `fallos/AAAA/MM/<momento>.json`: los intentos que se quedaron sin datos nuevos, con su motivo.

Versiones del método: `umbrales-1` suponía 5 m de radio para cualquier satélite sin dato, `umbrales-2` toma los tamaños de GCAT y `umbrales-3` usa además el error
de los datos medido con cuatro meses de catálogos.

Son resultados propios, calculados con datos públicos de [CelesTrak](https://celestrak.org) y, para el tamaño de los objetos, de
[GCAT, de J. McDowell](https://planet4589.org/space/gcat). **No sirven para operar satélites.** El código está en la
rama `main`.
