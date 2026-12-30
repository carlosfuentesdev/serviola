import {afterNextRender, Component, computed, DestroyRef, ElementRef, inject, input, signal, viewChild} from '@angular/core';
import {grupoDe, type Pareja, plural} from './texto';

const ALTO = 190;
const ARRIBA = 14;
const SUELO = 164;
const LADO = 8;
const DIA = 86_400_000;
/** De 1 entre 1.000 millones a 1 entre 100. */
const MINIMO = -9;
const MAXIMO = -2;

const altura = (probabilidad: number) => {
  const nivel = Math.min(MAXIMO, Math.max(MINIMO, Math.log10(Math.max(probabilidad, 1e-30))));
  return SUELO - ((nivel - MINIMO) / (MAXIMO - MINIMO)) * (SUELO - ARRIBA);
};

const dia = new Intl.DateTimeFormat('es-ES', {weekday: 'short', day: 'numeric', timeZone: 'UTC'});

/** Los próximos siete días de un vistazo: cada punto es una pareja, y su altura, lo probable que es el choque. */
@Component({
  selector: 'app-horizonte',
  template: `
    <figure class="horizonte" #caja>
      <svg [attr.viewBox]="'0 0 ' + ancho() + ' ${ALTO}'" [attr.height]="${ALTO}" role="img" [attr.aria-label]="descripcion()">
        <rect class="cielo" x="0" y="0" [attr.width]="ancho()" [attr.height]="nivel" />
        @for (d of dias(); track d.x) {
          <line class="dia" [attr.x1]="d.x" y1="0" [attr.x2]="d.x" y2="${SUELO}" />
          <text [attr.x]="d.x + 4" y="${ALTO - 8}">{{ d.texto }}</text>
        }
        @for (p of puntos(); track p.id) {
          @if (p.grupo === 'maniobra') {
            <path class="maniobra" [attr.d]="'M' + p.x + ' ' + (p.y - 8) + 'l8 8-8 8-8-8z'" />
          } @else {
            <circle [attr.class]="p.grupo" [attr.cx]="p.x" [attr.cy]="p.y" r="3" />
          }
        }
        <line class="nivel" x1="0" [attr.y1]="nivel" [attr.x2]="ancho()" [attr.y2]="nivel" />
        <text class="rotulo-nivel" [attr.x]="ancho() - 4" text-anchor="end" [attr.y]="nivel - 6">1 entre 10.000</text>
      </svg>
      <figcaption>
        Cada punto es una pareja de la lista, el día de su cruce más urgente. Cuanto más arriba, más probable el choque. Los rombos, por encima de la línea, piden preparar una maniobra; los
        puntos huecos aún no se pueden valorar bien.
      </figcaption>
    </figure>
  `,
})
export class Horizonte {
  readonly parejas = input.required<Pareja[]>();
  readonly desde = input.required<number>();
  readonly hasta = input.required<number>();

  protected readonly nivel = altura(1e-4);
  protected readonly ancho = signal(320);
  private readonly caja = viewChild.required<ElementRef<HTMLElement>>('caja');

  private readonly x = computed(() => {
    const [inicio, fin, util] = [this.desde(), this.hasta(), this.ancho() - 2 * LADO];
    return (momento: number) => LADO + ((momento - inicio) / (fin - inicio)) * util;
  });

  protected readonly dias = computed(() => {
    const marcas = [];
    const separacion = (DIA / (this.hasta() - this.desde())) * this.ancho();
    const cada = separacion < 52 ? 2 : 1;
    for (let t = Math.ceil(this.desde() / DIA) * DIA; t < this.hasta(); t += cada * DIA) {
      const x = this.x()(t);
      if (x < this.ancho() - 48) marcas.push({x, texto: dia.format(t)});
    }
    return marcas;
  });

  /** Los más urgentes se pintan los últimos, para que nada los tape. */
  protected readonly puntos = computed(() =>
    this.parejas()
      .map((p) => p.peor)
      .filter((a) => a.probabilidad !== null)
      .map((a) => ({id: a.id, grupo: grupoDe(a), x: this.x()(Date.parse(a.tca)), y: altura(a.probabilidad!)}))
      .sort((a, b) => b.y - a.y),
  );

  protected readonly descripcion = computed(() => {
    const cuantas = Map.groupBy(this.parejas(), (p) => grupoDe(p.peor));
    const n = (g: 'maniobra' | 'vigilar' | 'sinDatos') => plural(cuantas.get(g)?.length ?? 0, 'pareja', 'parejas');
    return `Parejas que se cruzan en los próximos siete días, según su probabilidad: ${n('maniobra')} por encima de 1 entre 10.000, ${n('vigilar')} por debajo que conviene vigilar y ${n('sinDatos')} que aún no se pueden valorar. La lista de después los detalla.`;
  });

  constructor() {
    const destruir = inject(DestroyRef);
    afterNextRender(() => {
      const caja = this.caja().nativeElement;
      const observador = new ResizeObserver(() => this.ancho.set(Math.max(280, Math.round(caja.clientWidth))));
      observador.observe(caja);
      destruir.onDestroy(() => observador.disconnect());
    });
  }
}
