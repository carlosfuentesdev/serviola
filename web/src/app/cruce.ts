import {Component, computed, input} from '@angular/core';
import type {Alerta} from './datos';
import {dibujar} from './geometria';
import {distancia} from './texto';

/** Dibujo del cruce visto de frente, a la misma escala en los dos ejes. */
@Component({
  selector: 'app-cruce',
  template: `
    <figure class="cruce">
      <svg viewBox="0 0 320 200" role="img" [attr.aria-label]="descripcion()">
        <line class="eje" x1="0" y1="100" x2="320" y2="100" />
        <line class="eje" x1="160" y1="0" x2="160" y2="200" />
        <ellipse
          class="zona"
          [attr.cx]="d().x"
          [attr.cy]="d().y"
          [attr.rx]="d().largo"
          [attr.ry]="d().corto"
          [attr.transform]="'rotate(' + d().giro + ' ' + d().x + ' ' + d().y + ')'"
        />
        <circle class="otro" [attr.cx]="d().x" [attr.cy]="d().y" r="4" />
        <circle class="propio" cx="160" cy="100" r="5" />
        <path class="regla" [attr.d]="'M8 188v4h' + d().regla.largo + 'v-4'" />
        <text x="8" y="182">{{ distancia(d().regla.km) }}</text>
      </svg>
      <figcaption>
        El anillo del centro es <span translate="no">{{ alerta().principal.nombre }}</span> y el punto, el otro objeto. En la zona sombreada está 99 de cada 100 veces, si el error es el que
        suponemos. En vertical, la altura.
      </figcaption>
    </figure>
  `,
})
export class Cruce {
  readonly alerta = input.required<Alerta>();
  protected readonly distancia = distancia;
  protected readonly d = computed(() => dibujar(this.alerta().plano, 320, 200));
  protected readonly descripcion = computed(() => {
    const p = this.alerta().plano;
    return `Dibujo del cruce: ${distancia(p.y)} de separación en altura y ${distancia(p.x)} de lado. El error típico es de ${distancia(Math.sqrt(p.cyy))} en altura y de ${distancia(Math.sqrt(p.cxx))} de lado.`;
  });
}
