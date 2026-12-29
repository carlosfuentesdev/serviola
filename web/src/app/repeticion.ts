import {Component, computed, ElementRef, inject, input, signal} from '@angular/core';
import type {Aviso, Caso} from './datos';
import {conDecimal, distancia, plural, porcentaje, unoEntre} from './texto';

/** El corte del reto de la ESA: hasta dos días antes del cruce. */
const CORTE_DIAS = 2;
const GRAVE = -6;
const [ANCHO, ALTO, SUELO] = [320, 190, 160];
const [MINIMO, MAXIMO] = [-12, -2];

const px = (dias: number) => 8 + ((7 - Math.min(dias, 7)) / 7) * (ANCHO - 16);
const py = (riesgo: number) => SUELO - ((Math.min(MAXIMO, Math.max(MINIMO, riesgo)) - MINIMO) / (MAXIMO - MINIMO)) * (SUELO - 12);

/** Un caso real cada vez: se decide con lo que se sabía y después se enseña el final. */
@Component({
  selector: 'app-repeticion',
  template: `
    @if (caso(); as c) {
      <div class="repeticion">
        <figure>
          <svg viewBox="0 0 ${ANCHO} ${ALTO}" role="img" [attr.aria-label]="descripcion()">
            <rect class="cielo" x="0" y="0" width="${ANCHO}" [attr.height]="nivel" />
            <line class="nivel" x1="0" [attr.y1]="nivel" x2="${ANCHO}" [attr.y2]="nivel" />
            <text class="rotulo-nivel" x="4" [attr.y]="nivel - 5">1 entre un millón</text>
            <line class="dia" [attr.x1]="corte" y1="0" [attr.x2]="corte" y2="${SUELO}" />
            <polyline class="riesgo" [attr.points]="linea()" />
            @for (a of visibles(); track a.dias) {
              <circle class="vigilar" [attr.cx]="px(a.dias)" [attr.cy]="py(a.riesgo)" r="3" />
            }
            <text x="4" y="${ALTO - 10}">7 días antes</text>
            <text [attr.x]="corte" y="${ALTO - 10}" text-anchor="middle">2 días</text>
            <text x="${ANCHO - 4}" y="${ALTO - 10}" text-anchor="end">Cruce</text>
          </svg>
          <figcaption>Cada punto es un aviso. Cuanto más arriba, más probable el choque.</figcaption>
        </figure>
        <div>
          <h4 tabindex="-1">Caso {{ indice() + 1 }} de {{ casos().length }}</h4>
          <p>
            A dos días, la ESA calculaba <strong>{{ unoEntre(ultimo().riesgo) }}</strong
            >, con {{ distancia(ultimo().distanciaM / 1000) }} de distancia prevista. Se cruzan a {{ conDecimal(c.velocidadKms) }} km/s.
          </p>
          @if (decision() === null) {
            <p>¿Acabará con más de 1 entre un millón?</p>
            <p class="botones">
              <button type="button" class="boton" (click)="decidir(true)">Sí, la revisaría</button>
              <button type="button" class="boton" (click)="decidir(false)">No, la dejaría</button>
            </p>
          } @else {
            <p role="status">
              <strong>{{ decision() === grave() ? 'Has acertado.' : 'No ha sido así.' }}</strong>
              El último aviso decía {{ unoEntre(c.final) }}: {{ grave() ? 'acabó siendo grave' : 'no fue grave' }}. Nuestro modelo le daba un {{ porcentaje(c.probabilidadAlto) }} de acabar
              así.
            </p>
            <button type="button" class="boton" (click)="seguir()">{{ indice() + 1 < casos().length ? 'Siguiente caso' : 'Ver el resultado' }}</button>
          }
          @if (marcador(); as m) {
            <p class="nota">{{ m }}</p>
          }
        </div>
      </div>
    } @else {
      <h4 tabindex="-1">Has terminado</h4>
      <p>{{ marcador() }}</p>
      <button type="button" class="boton" (click)="otraVez()">Empezar otra vez</button>
    }
  `,
})
export class Repeticion {
  readonly casos = input.required<Caso[]>();
  protected readonly unoEntre = (riesgo: number) => unoEntre(10 ** riesgo);
  protected readonly distancia = distancia;
  protected readonly conDecimal = conDecimal;
  protected readonly porcentaje = porcentaje;
  protected readonly px = px;
  protected readonly py = py;
  protected readonly nivel = py(GRAVE);
  protected readonly corte = px(CORTE_DIAS);

  protected readonly indice = signal(0);
  protected readonly decision = signal<boolean | null>(null);
  private readonly aciertos = signal({tuyos: 0, regla: 0, de: 0});
  private readonly sitio = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly caso = computed(() => this.casos()[this.indice()]);
  private readonly conocidos = computed(() => this.caso()!.avisos.filter((a) => a.dias >= CORTE_DIAS));
  protected readonly ultimo = computed(() => this.conocidos().at(-1)!);
  protected readonly visibles = computed((): Aviso[] => (this.decision() === null ? this.conocidos() : this.caso()!.avisos));
  protected readonly linea = computed(() =>
    this.visibles()
      .map((a) => `${px(a.dias).toFixed(1)},${py(a.riesgo).toFixed(1)}`)
      .join(' '),
  );
  protected readonly grave = computed(() => this.caso()!.final >= GRAVE);
  protected readonly marcador = computed(() => {
    const {tuyos, regla, de} = this.aciertos();
    return de ? `Aciertas ${tuyos} de ${de}. Repitiendo el último aviso conocido se aciertan ${regla}.` : '';
  });
  protected readonly descripcion = computed(() => {
    const v = this.visibles();
    const trozo = (a: Aviso) => `${conDecimal(a.dias)} días antes, ${this.unoEntre(a.riesgo)}`;
    return `Evolución de la probabilidad en ${plural(v.length, 'aviso', 'avisos')}. El primero, ${trozo(v[0]!)}. El último, ${trozo(v.at(-1)!)}.`;
  });

  protected decidir(si: boolean): void {
    this.decision.set(si);
    const [grave, regla] = [this.grave(), this.ultimo().riesgo >= GRAVE];
    this.aciertos.update((a) => ({tuyos: a.tuyos + Number(si === grave), regla: a.regla + Number(regla === grave), de: a.de + 1}));
  }

  protected seguir(): void {
    this.indice.update((i) => i + 1);
    this.decision.set(null);
    // El botón pulsado desaparece: el foco pasa al título del caso nuevo.
    setTimeout(() => this.sitio.nativeElement.querySelector('h4')?.focus());
  }

  protected otraVez(): void {
    this.aciertos.set({tuyos: 0, regla: 0, de: 0});
    this.indice.set(-1);
    this.seguir();
  }
}
