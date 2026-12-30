import {afterNextRender, Component, DestroyRef, effect, ElementRef, inject, input, output, signal, viewChild} from '@angular/core';
import {contar, posicion, type Recorrido} from '../../globo/interpolar';
import {leerRecorridos} from './datos';
import {tierraFirme} from './tierra';

type Vector = readonly [number, number, number];

const RADIO_KM = 6371;
/** El camino dibujado: tres cuartos de hora antes y después del cruce. */
const ANTES = -45 * 60;
/** El movimiento son los últimos 24 minutos, contados en menos de cinco segundos. Antes, los dos están detrás de la Tierra. Después se para solo. */
const SALIDA = -24 * 60;
const DURACION = 4500;
const COLOR = {tierra: '#5f929b', mar: ['#17333d', '#0a171c'], borde: '#3c6570', propio: '#ff9466', otro: '#f2f6f5'};

/**
 * El cruce más urgente sobre la Tierra. Se dibuja aquí, sin Cesium: la portada pesaría seis veces más. Las posiciones son las mismas que usa la
 * página del globo.
 */
@Component({
  selector: 'app-esfera',
  template: `
    <canvas #lienzo role="img" [attr.aria-label]="descripcion()"></canvas>
    @if (recorrido()) {
      <button type="button" class="repetir" (click)="mover()">Ver cómo se acercan</button>
    }
  `,
})
export class Esfera {
  readonly cruce = input.required<string>();
  /** Si la última pasada trae el camino de este cruce. */
  readonly hayCamino = output<boolean>();

  protected readonly recorrido = signal<Recorrido | null>(null);
  protected readonly descripcion = signal('La Tierra');

  private readonly lienzo = viewChild.required<ElementRef<HTMLCanvasElement>>('lienzo');
  private readonly tierra = tierraFirme();
  private readonly fondo = document.createElement('canvas');
  private lado = 0;
  private escala = 1;
  private ejes: [Vector, Vector, Vector] = [[0, 1, 0], [0, 0, 1], [1, 0, 0]];
  private segundos = 0;
  private reloj = 0;

  constructor() {
    const destruir = inject(DestroyRef);
    effect(() => void this.cargar(this.cruce()));
    afterNextRender(() => {
      const lienzo = this.lienzo().nativeElement;
      const observador = new ResizeObserver(() => this.medir());
      observador.observe(lienzo);
      destruir.onDestroy(() => {
        observador.disconnect();
        cancelAnimationFrame(this.reloj);
      });
    });
  }

  protected mover(): void {
    cancelAnimationFrame(this.reloj);
    const inicio = performance.now();
    const avanzar = (ahora: number) => {
      const parte = Math.min(1, Math.max(0, (ahora - inicio) / DURACION));
      // Frena al llegar al cruce, que es lo que hay que ver.
      this.segundos = SALIDA * (1 - parte) ** 2;
      this.pintar();
      if (parte < 1) this.reloj = requestAnimationFrame(avanzar);
    };
    this.reloj = requestAnimationFrame(avanzar);
  }

  private async cargar(id: string): Promise<void> {
    const todos = await leerRecorridos();
    if (id !== this.cruce()) return;
    const r = todos && Object.hasOwn(todos, id) ? todos[id]! : null;
    this.recorrido.set(r);
    this.hayCamino.emit(r !== null);
    this.segundos = 0;
    this.descripcion.set(r ? `La Tierra, con el camino de ${r.nombres[0]} y el de ${r.nombres[1]} hasta donde se cruzan. ${contar(r, 0)}` : 'La Tierra');
    this.encuadrar();
    this.pintarFondo();
    this.pintar();
    if (r && !matchMedia('(prefers-reduced-motion: reduce)').matches) this.cuandoSeVea(() => this.mover());
  }

  private cuandoSeVea(hacer: () => void): void {
    const observador = new IntersectionObserver((vistas) => {
      if (!vistas.some((v) => v.isIntersecting)) return;
      observador.disconnect();
      hacer();
    }, {threshold: 0.5});
    observador.observe(this.lienzo().nativeElement);
  }

  /** Se mira algo de lado, para que se note la altura de las órbitas. */
  private encuadrar(): void {
    const r = this.recorrido();
    const [x, y, z] = r ? posicion(r.km[0], r.pasoSegundos, 0) : [RADIO_KM, 0, 2500];
    const latitud = Math.max(-1, Math.min(1, Math.atan2(z, Math.hypot(x, y)) * 0.75));
    const longitud = Math.atan2(y, x) + 0.45;
    const haciaFuera: Vector = [Math.cos(latitud) * Math.cos(longitud), Math.cos(latitud) * Math.sin(longitud), Math.sin(latitud)];
    const derecha: Vector = [-Math.sin(longitud), Math.cos(longitud), 0];
    const arriba: Vector = [-Math.sin(latitud) * Math.cos(longitud), -Math.sin(latitud) * Math.sin(longitud), Math.cos(latitud)];
    this.ejes = [derecha, arriba, haciaFuera];
    let mayor = RADIO_KM * 1.04;
    for (const km of r?.km ?? []) for (let i = 0; i < km.length; i += 3) mayor = Math.max(mayor, Math.hypot(km[i]!, km[i + 1]!, km[i + 2]!));
    this.escala = 0.47 / mayor;
  }

  private medir(): void {
    const lienzo = this.lienzo().nativeElement;
    const lado = Math.round(lienzo.clientWidth * Math.min(2, devicePixelRatio));
    if (!lado || lado === this.lado) return;
    this.lado = lienzo.width = lienzo.height = this.fondo.width = this.fondo.height = lado;
    this.pintarFondo();
    this.pintar();
  }

  /** De la Tierra a la pantalla. El tercero es la profundidad: positiva, por delante. */
  private proyectar(x: number, y: number, z: number): Vector {
    const [d, a, f] = this.ejes;
    const k = this.escala * this.lado;
    return [this.lado / 2 + k * (x * d[0] + y * d[1] + z * d[2]), this.lado / 2 - k * (x * a[0] + y * a[1] + z * a[2]), k * (x * f[0] + y * f[1] + z * f[2])];
  }

  private pintarFondo(): void {
    const c = this.fondo.getContext('2d');
    if (!c || !this.lado) return;
    const [medio, radio] = [this.lado / 2, RADIO_KM * this.escala * this.lado];
    c.clearRect(0, 0, this.lado, this.lado);
    const mar = c.createRadialGradient(medio - radio * 0.35, medio - radio * 0.4, 0, medio, medio, radio);
    mar.addColorStop(0, COLOR.mar[0]!);
    mar.addColorStop(1, COLOR.mar[1]!);
    c.fillStyle = mar;
    c.strokeStyle = COLOR.borde;
    c.lineWidth = this.lado / 500;
    c.beginPath();
    c.arc(medio, medio, radio, 0, 2 * Math.PI);
    c.fill();
    c.stroke();
    c.fillStyle = COLOR.tierra;
    const punto = radio * 0.0125;
    for (let i = 0; i < this.tierra.length; i += 3) {
      const [x, y, z] = this.proyectar(this.tierra[i]! * RADIO_KM, this.tierra[i + 1]! * RADIO_KM, this.tierra[i + 2]! * RADIO_KM);
      if (z <= 0) continue;
      const frente = z / radio;
      c.globalAlpha = 0.25 + 0.75 * frente;
      c.beginPath();
      c.arc(x, y, punto * (0.5 + 0.5 * frente), 0, 2 * Math.PI);
      c.fill();
    }
    c.globalAlpha = 1;
  }

  private pintar(): void {
    const c = this.lienzo().nativeElement.getContext('2d');
    if (!c || !this.lado) return;
    c.clearRect(0, 0, this.lado, this.lado);
    c.drawImage(this.fondo, 0, 0);
    const r = this.recorrido();
    if (!r) return;
    const u = this.lado / 500;
    const colores = [COLOR.propio, COLOR.otro];
    r.km.forEach((km, i) => this.pintarCamino(c, km, r.pasoSegundos, colores[i]!, u));
    // Un punto y un anillo, como en el dibujo del cruce: se distinguen aunque estén en el mismo sitio.
    const [propio, otro] = r.km.map((km) => this.proyectar(...posicion(km, r.pasoSegundos, this.segundos))) as [Vector, Vector];
    if (!this.tapado(otro)) {
      c.fillStyle = COLOR.otro;
      c.beginPath();
      c.arc(otro[0], otro[1], 5 * u, 0, 2 * Math.PI);
      c.fill();
    }
    if (!this.tapado(propio)) {
      c.strokeStyle = COLOR.propio;
      c.lineWidth = 3.5 * u;
      c.beginPath();
      c.arc(propio[0], propio[1], 11 * u, 0, 2 * Math.PI);
      c.stroke();
    }
  }

  /** Lo recorrido, entero; lo que falta, tenue. */
  private pintarCamino(c: CanvasRenderingContext2D, km: readonly number[], paso: number, color: string, u: number): void {
    c.strokeStyle = color;
    c.lineWidth = 2 * u;
    let antes = this.proyectar(...posicion(km, paso, ANTES));
    for (let t = ANTES + 45; t <= -ANTES; t += 45) {
      const ahora = this.proyectar(...posicion(km, paso, t));
      if (!this.tapado(antes) && !this.tapado(ahora)) {
        c.globalAlpha = t <= this.segundos ? 0.95 : 0.28;
        c.beginPath();
        c.moveTo(antes[0], antes[1]);
        c.lineTo(ahora[0], ahora[1]);
        c.stroke();
      }
      antes = ahora;
    }
    c.globalAlpha = 1;
  }

  private tapado([x, y, z]: Vector): boolean {
    return z < 0 && Math.hypot(x - this.lado / 2, y - this.lado / 2) < RADIO_KM * this.escala * this.lado;
  }
}
