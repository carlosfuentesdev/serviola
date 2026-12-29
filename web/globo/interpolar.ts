/** Un cruce listo para dibujar: posiciones cada tres minutos, con el cruce en la del medio. */
export interface Recorrido {
  tca: string;
  pasoSegundos: number;
  nombres: [string, string];
  /** x, y, z, x, y, z… en kilómetros, sobre ejes que giran con la Tierra. */
  km: [number[], number[]];
}

/** Dónde está a tantos segundos del cruce, con el polinomio que pasa por las cuatro posiciones más cercanas. */
export function posicion(km: readonly number[], pasoSegundos: number, segundos: number): [number, number, number] {
  const total = km.length / 3;
  const donde = segundos / pasoSegundos + (total - 1) / 2;
  const primero = Math.min(Math.max(Math.floor(donde) - 1, 0), total - 4);
  const suma: [number, number, number] = [0, 0, 0];
  for (let i = primero; i < primero + 4; i++) {
    let peso = 1;
    for (let j = primero; j < primero + 4; j++) if (j !== i) peso *= (donde - j) / (i - j);
    for (let eje = 0; eje < 3; eje++) suma[eje]! += peso * km[3 * i + eje]!;
  }
  return suma;
}

export function separacion(r: Recorrido, segundos: number): number {
  const [a, b] = r.km.map((km) => posicion(km, r.pasoSegundos, segundos)) as [[number, number, number], [number, number, number]];
  return Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
}

/** Una frase con lo que se ve. Las posiciones van en kilómetros enteros: de cerca, no se da la cifra. */
export function contar(r: Recorrido, segundos: number): string {
  const minutos = Math.round(Math.abs(segundos) / 60);
  const plural = minutos === 1 ? 'minuto' : 'minutos';
  const cuando = minutos === 0 ? 'En el cruce' : segundos < 0 ? `${minutos} ${plural} antes del cruce` : `${minutos} ${plural} después del cruce`;
  const km = separacion(r, segundos);
  return `${cuando}, ${km < 20 ? 'casi en el mismo sitio' : `a ${new Intl.NumberFormat('es-ES', {useGrouping: 'always', maximumSignificantDigits: 2}).format(km)} km uno del otro`}.`;
}
