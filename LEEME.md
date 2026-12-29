# Bitácora de Serviola

Todo lo que el sistema ha dicho, pasada a pasada. Solo se añade: una prueba en cada pasada y una regla del repositorio impiden cambiar lo escrito.

- `predicciones/AAAA/MM/<pasada>.csv`: una fila por acercamiento previsto a menos de 5 km, con la propuesta y sus motivos. Solo entran
  cruces que aún no habían ocurrido, así que la fecha del commit demuestra que la predicción se hizo antes. Cada fila dice con qué versión del
  método se calculó.
- `pasadas/AAAA/MM/<pasada>.json`: de dónde salieron los datos, cuánto se cribó y cómo quedó la comparación con SOCRATES.

Son resultados propios, calculados con datos públicos de [CelesTrak](https://celestrak.org). **No sirven para operar satélites.** El código está en la
rama `main`.
