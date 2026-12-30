import {afterNextRender, Component, computed, DestroyRef, ElementRef, inject, input, signal, viewChild} from '@angular/core';
import {rejilla} from './geometria';
import {Signo} from './signo';
import {cifra, type Grupo} from './texto';

const ORDEN: Grupo[] = ['maniobra', 'vigilar', 'sinDatos', 'descartar'];
const FRASES: Record<Grupo, [string, string]> = {
  maniobra: ['pide preparar una maniobra', 'piden preparar una maniobra'],
  vigilar: ['conviene vigilarlo', 'conviene vigilarlos'],
  sinDatos: ['aún no se puede valorar bien', 'aún no se pueden valorar bien'],
  descartar: ['se descarta, con su motivo', 'se descartan, con su motivo'],
};

/** Todos los acercamientos a la vez, un punto por cada uno. Es el embudo del día sin escalas que engañen: se ven los pocos entre los muchos. */
@Component({
  selector: 'app-campo',
  imports: [Signo],
  template: `
    <figure class="campo" #caja>
      <svg [attr.viewBox]="'0 0 ' + ancho() + ' ' + r().alto" [attr.height]="r().alto" role="img" [attr.aria-label]="'Un punto por cada acercamiento: ' + descripcion()">
        <path class="p-descartar" [attr.d]="capas().descartar" [attr.stroke-width]="r().celda * 0.3" />
        <path class="p-sinDatos" [attr.d]="capas().sinDatos" />
        <path class="p-vigilar" [attr.d]="capas().vigilar" [attr.stroke-width]="r().celda * 0.72" />
        <path class="p-maniobra" [attr.d]="capas().maniobra" />
      </svg>
      <figcaption>
        <ul class="reparto">
          @for (g of reparto(); track g.grupo) {
            <li [class]="g.grupo">
              <app-signo [grupo]="g.grupo" />&ngsp;<strong>{{ cifra(g.n) }}</strong>&ngsp;<span>{{ g.frase }}</span>
            </li>
          }
          @if (pasados()) {
            <li class="pasados">
              <strong>{{ cifra(pasados()) }}</strong>&ngsp;<span>{{ pasados() === 1 ? 'no se descartaba y ya ha pasado' : 'no se descartaban y ya han pasado' }}</span>
            </li>
          }
        </ul>
      </figcaption>
    </figure>
  `,
})
export class Campo {
  /** Cuántos acercamientos quedan por ocurrir en cada grupo. */
  readonly cuantos = input.required<Record<Grupo, number>>();
  readonly pasados = input.required<number>();
  protected readonly cifra = cifra;
  protected readonly ancho = signal(600);
  private readonly caja = viewChild.required<ElementRef<HTMLElement>>('caja');

  private readonly total = computed(() => ORDEN.reduce((n, g) => n + this.cuantos()[g], this.pasados()));
  protected readonly r = computed(() => rejilla(this.total(), this.ancho(), this.ancho() < 480 ? 200 : 190));
  protected readonly reparto = computed(() =>
    ORDEN.map((grupo) => ({grupo, n: this.cuantos()[grupo], frase: FRASES[grupo][this.cuantos()[grupo] === 1 ? 0 : 1]})),
  );
  protected readonly descripcion = computed(() =>
    this.reparto()
      .map((g) => `${cifra(g.n)} ${g.frase}`)
      .join('; '),
  );

  protected readonly capas = computed(() => {
    const {celda, columnas} = this.r();
    const capas: Record<Grupo, string> = {maniobra: '', vigilar: '', sinDatos: '', descartar: ''};
    const [grande, hueco] = [celda * 0.95, celda * 0.32];
    let i = 0;
    for (const grupo of ORDEN) {
      const n = this.cuantos()[grupo] + (grupo === 'descartar' ? this.pasados() : 0);
      const trozos: string[] = [];
      for (let k = 0; k < n; k++, i++) {
        const x = ((i % columnas) + 0.5) * celda;
        const y = (Math.floor(i / columnas) + 0.5) * celda;
        if (grupo === 'maniobra') trozos.push(`M${f(x)} ${f(y - grande)}l${f(grande)} ${f(grande)}-${f(grande)} ${f(grande)}-${f(grande)}-${f(grande)}z`);
        else if (grupo === 'sinDatos') trozos.push(`M${f(x - hueco)} ${f(y)}a${f(hueco)} ${f(hueco)} 0 1 0 ${f(2 * hueco)} 0a${f(hueco)} ${f(hueco)} 0 1 0-${f(2 * hueco)} 0`);
        else trozos.push(`M${f(x)} ${f(y)}h0`);
      }
      capas[grupo] = trozos.join('');
    }
    return capas;
  });

  constructor() {
    const destruir = inject(DestroyRef);
    afterNextRender(() => {
      const caja = this.caja().nativeElement;
      const observador = new ResizeObserver(() => this.ancho.set(Math.max(260, Math.round(caja.clientWidth))));
      observador.observe(caja);
      destruir.onDestroy(() => observador.disconnect());
    });
  }
}

const f = (x: number) => String(Math.round(x * 10) / 10);
