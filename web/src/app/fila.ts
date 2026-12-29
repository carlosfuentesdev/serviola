import {Component, computed, inject, input, signal} from '@angular/core';
import {Cruce} from './cruce';
import {cambio, conDecimal, distancia, duracion, explicar, fecha, grupoDe, type Pareja, tipo, unoEntre} from './texto';
import {Vistas} from './vistas';

/** Una alerta: en una línea lo que hace falta para decidir si se mira, y dentro el porqué. */
@Component({
  selector: 'app-fila',
  imports: [Cruce],
  template: `
    <details [class.vista]="vista()" (toggle)="abierta.set($any($event.target).open)">
      <summary>
        <span class="quien"
          ><strong>{{ a().principal.nombre }}</strong> con {{ a().otro.nombre }}
          @if (vista()) {
            <span class="marca-vista">Mirada</span>
          }
        </span>
        <span class="cuando">en {{ falta() }}</span>
        <span class="dato"><span class="rotulo">Probabilidad</span> {{ unoEntre(a().probabilidad) }}</span>
        <span class="dato"><span class="rotulo">Distancia</span> {{ distancia(a().distanciaKm) }}</span>
      </summary>
      @if (abierta()) {
        <div class="ficha">
          <div class="porque">
            <h3>{{ TITULOS[grupo()] }}</h3>
            <ul>
              @for (m of a().motivos; track m) {
                <li>{{ explicar(m, a()) }}</li>
              }
            </ul>
            <p>{{ cambio(a()) }}</p>
            @if (pareja().resto.length) {
              <p>
                Se cruzan otras {{ pareja().resto.length === 1 ? 'una vez' : pareja().resto.length + ' veces' }} con la misma propuesta. Esta es la más
                probable. Las otras: {{ otras() }}.
              </p>
            }
            <button type="button" class="boton" [attr.aria-pressed]="vista()" (click)="vistas.cambiar(a())">
              {{ vista() ? 'Volver a dejarla por mirar' : 'Ya la he mirado' }}
            </button>
          </div>
          <app-cruce [alerta]="a()" />
          <dl class="cifras">
            <div>
              <dt>Momento del cruce</dt>
              <dd>{{ fecha(a().tca) }}</dd>
              <dd class="que">Cuándo estarán más cerca.</dd>
            </div>
            <div>
              <dt>Distancia mínima</dt>
              <dd>{{ distancia(a().distanciaKm) }}</dd>
              <dd class="que">La prevista. La real puede ser mayor o menor, según el error de los datos.</dd>
            </div>
            <div>
              <dt>Diferencia de altura</dt>
              <dd>{{ distancia(a().alturaKm) }}</dd>
              <dd class="que">Es lo que mejor se conoce de una órbita, y por eso pesa tanto.</dd>
            </div>
            <div>
              <dt>Probabilidad de choque</dt>
              <dd>{{ unoEntre(a().probabilidad) }}</dd>
              <dd class="que">Estimada con la distancia, el error de los datos y el tamaño de los dos objetos.</dd>
            </div>
            <div>
              <dt>En el peor caso</dt>
              <dd>{{ unoEntre(a().peorCaso) }}</dd>
              <dd class="que">La mayor que saldría si el error de los datos fuera otro.</dd>
            </div>
            <div>
              <dt>Velocidad al cruzarse</dt>
              <dd>{{ conDecimal(a().velocidadKms) }} km/s</dd>
              <dd class="que">La de uno respecto al otro. Una bala de fusil va a cerca de 1 km/s.</dd>
            </div>
            <div>
              <dt>Edad de los datos en el cruce</dt>
              <dd>{{ conDecimal(a().principal.edadDatosDias) }} y {{ conDecimal(a().otro.edadDatosDias) }} días</dd>
              <dd class="que">La del satélite y la del otro objeto. Cuanto más viejos, más error.</dd>
            </div>
            <div>
              <dt>Tamaño conjunto</dt>
              <dd>{{ conDecimal(a().radioM) }} m de radio</dd>
              <dd class="que">Casi siempre supuesto: los datos públicos rara vez dan el real.</dd>
            </div>
            <div>
              <dt>Números de catálogo</dt>
              <dd>{{ a().principal.norad }} y {{ a().otro.norad }}</dd>
              <dd class="que">El otro objeto es: {{ tipo(a()) }}.</dd>
            </div>
          </dl>
        </div>
      }
    </details>
  `,
})
export class FilaPareja {
  readonly pareja = input.required<Pareja>();
  readonly ahora = input.required<number>();

  protected readonly TITULOS = {
    maniobra: 'Por qué preparar una maniobra',
    vigilar: 'Por qué vigilarla',
    sinDatos: 'Por qué no se puede saber todavía',
    descartar: 'Por qué se descarta',
  };
  protected readonly unoEntre = unoEntre;
  protected readonly distancia = distancia;
  protected readonly conDecimal = conDecimal;
  protected readonly fecha = fecha;
  protected readonly explicar = explicar;
  protected readonly cambio = cambio;
  protected readonly tipo = tipo;

  protected readonly vistas = inject(Vistas);
  protected readonly abierta = signal(false);
  protected readonly a = computed(() => this.pareja().peor);
  protected readonly grupo = computed(() => grupoDe(this.a()));
  protected readonly vista = computed(() => this.vistas.tiene(this.a()));
  protected readonly falta = computed(() => duracion(Date.parse(this.a().tca) - this.ahora()));
  protected readonly otras = computed(() => this.pareja().resto.map((c) => `${fecha(c.tca)} (${distancia(c.distanciaKm)})`).join('; '));
}
