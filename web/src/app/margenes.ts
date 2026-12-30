import {Component, computed, input} from '@angular/core';
import {puntos} from './texto';

export interface Margen {
  nombre: string;
  /** Mejora en precisión media, de 0 a 1, y su margen del 95 %. */
  valor: number;
  ic: readonly [number, number];
}

/** La misma escala en todas las gráficas: así se ve que en un examen se gana y en el otro no. */
const [MINIMO, MAXIMO] = [-0.25, 0.4];
const sitio = (v: number) => `${((100 * (Math.min(MAXIMO, Math.max(MINIMO, v)) - MINIMO)) / (MAXIMO - MINIMO)).toFixed(2)}%`;

/** Cuánto mejora cada método a la referencia. Si la raya toca la línea del cero, la diferencia puede ser suerte. */
@Component({
  selector: 'app-margenes',
  template: `
    <div class="margenes">
      <p class="ejes" aria-hidden="true"><span>Peor</span><span>Igual que {{ referencia() }}</span><span>Mejor</span></p>
      <ul>
        @for (m of filas(); track m.nombre) {
          <li [class]="m.clase">
            <span class="metodo">{{ m.nombre }}</span>
            <svg height="30" aria-hidden="true">
              <line class="cero" [attr.x1]="cero" y1="0" [attr.x2]="cero" y2="30" />
              <line class="margen" [attr.x1]="m.desde" y1="15" [attr.x2]="m.hasta" y2="15" />
              <circle [attr.cx]="m.x" cy="15" r="6" />
            </svg>
            <span class="veredicto"
              ><strong>{{ m.veredicto }}</strong> {{ m.texto }}</span
            >
          </li>
        }
      </ul>
    </div>
  `,
})
export class Margenes {
  readonly margenes = input.required<Margen[]>();
  readonly referencia = input.required<string>();
  protected readonly cero = sitio(0);
  protected readonly filas = computed(() =>
    this.margenes().map((m) => {
      const clase = m.ic[0] > 0 ? 'gana' : m.ic[1] < 0 ? 'pierde' : 'duda';
      return {
        nombre: m.nombre,
        clase,
        x: sitio(m.valor),
        desde: sitio(m.ic[0]),
        hasta: sitio(m.ic[1]),
        veredicto: {gana: 'Mejora.', pierde: 'Sale peor.', duda: 'No se demuestra.'}[clase],
        texto: `${puntos(m.valor)} puntos, entre ${puntos(m.ic[0])} y ${puntos(m.ic[1])}`,
      };
    }),
  );
}
