import {Component, input} from '@angular/core';
import type {Grupo} from './texto';

/** La figura de cada grupo. Es la misma en el titular, en la gráfica y en la lista, para distinguirlos sin depender del color. */
@Component({
  selector: 'app-signo',
  template: `
    <svg class="signo" [class]="grupo()" viewBox="0 0 16 16" width="16" height="16" aria-hidden="true">
      @switch (grupo()) {
        @case ('maniobra') {
          <path class="maniobra" d="M8 .5 15.5 8 8 15.5.5 8Z" />
        }
        @case ('vigilar') {
          <circle class="vigilar" cx="8" cy="8" r="5.5" />
        }
        @case ('sinDatos') {
          <circle class="sinDatos" cx="8" cy="8" r="5" />
        }
        @default {
          <circle class="descartar" cx="8" cy="8" r="2" />
        }
      }
    </svg>
  `,
})
export class Signo {
  readonly grupo = input.required<Grupo>();
}
