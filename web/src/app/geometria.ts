import type {Plano} from './datos';

/** El dibujo del cruce, en unidades de un lienzo de `ancho` por `alto` con el satélite vigilado en el centro. */
export interface Dibujo {
  x: number;
  y: number;
  /** Zona donde el otro objeto está 99 de cada 100 veces: tres errores típicos en cada dirección. */
  largo: number;
  corto: number;
  giro: number;
  regla: {km: number; largo: number};
}

const MARGEN = 1.12;

export function dibujar(p: Plano, ancho: number, alto: number): Dibujo {
  const medio = (p.cxx + p.cyy) / 2;
  const brazo = Math.hypot((p.cxx - p.cyy) / 2, p.cxy);
  const mayor = 3 * Math.sqrt(medio + brazo);
  const menor = 3 * Math.sqrt(Math.max(0, medio - brazo));
  const angulo = 0.5 * Math.atan2(2 * p.cxy, p.cxx - p.cyy);
  const alcanceX = Math.abs(p.x) + 3 * Math.sqrt(p.cxx);
  const alcanceY = Math.abs(p.y) + 3 * Math.sqrt(p.cyy);
  // La misma escala en los dos ejes: deformarlo engañaría sobre cuánto se separan.
  const escala = Math.min(ancho / 2 / (alcanceX * MARGEN), alto / 2 / (alcanceY * MARGEN));
  const km = redondo(ancho / 4 / escala);
  return {
    x: ancho / 2 + p.x * escala,
    y: alto / 2 - p.y * escala,
    largo: Math.max(mayor * escala, 1.5),
    corto: Math.max(menor * escala, 1.5),
    giro: (-angulo * 180) / Math.PI,
    regla: {km, largo: km * escala},
  };
}

/** El mayor de 1, 2 o 5 por una potencia de diez que no pasa de `tope`. */
export function redondo(tope: number): number {
  const base = 10 ** Math.floor(Math.log10(tope));
  const veces = tope / base;
  return (veces >= 5 ? 5 : veces >= 2 ? 2 : 1) * base;
}

/** Cuadrícula que reparte `total` puntos en un ancho dado y queda más o menos con el alto pedido. */
export function rejilla(total: number, ancho: number, alto: number): {celda: number; columnas: number; alto: number} {
  const columnas = Math.max(1, Math.ceil(ancho / Math.min(14, Math.max(5, Math.sqrt((ancho * alto) / Math.max(1, total))))));
  const celda = ancho / columnas;
  return {celda, columnas, alto: Math.ceil(Math.ceil(total / columnas) * celda) + 2};
}
