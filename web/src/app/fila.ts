import {Component, computed, inject, input, linkedSignal, signal} from '@angular/core';
import {Cruce} from './cruce';
import type {Maniobra} from './datos';
import {Esfera} from './esfera';
import {cambio, conDecimal, describirPlan, describirTamano, distancia, duracion, enCien, explicar, fecha, fechaLarga, grupoDe, type Pareja, tamanoSupuesto, tipo, unoEntre} from './texto';
import {Vistas} from './vistas';

/** Una alerta: en una línea lo que hace falta para decidir si se mira, y dentro el porqué. */
@Component({
  selector: 'app-fila',
  imports: [Cruce, Esfera],
  template: `
    <details [class.vista]="vista()" (toggle)="abierta.set($any($event.target).open)">
      <summary>
        <span class="quien"
          ><strong>{{ a().principal.nombre }}</strong> con {{ a().otro.nombre }}
          @if (vista()) {
            <span class="marca-vista">Mirada</span>
          }
          @if (dudosa()) {
            <span class="marca-tamano">Depende de un tamaño supuesto</span>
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
            @if (dudosa()) {
              <p>No se conoce el tamaño de uno de los dos. La probabilidad va con el cuadrado del tamaño conjunto: con la mitad, sería cuatro veces menor.</p>
            }
            <p>{{ cambio(a(), hayAnterior()) }}</p>
            @if (pareja().resto.length) {
              <p>
                Se cruzan {{ pareja().resto.length === 1 ? 'otra vez' : 'otras ' + pareja().resto.length + ' veces' }} esta semana, con menos urgencia:
                {{ otras() }}.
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
              <dt>Acabar a menos de 1 km</dt>
              <dd>{{ porcentajeDeCerca() }}</dd>
              <dd class="que">Que pasen así de cerca no es chocar, pero esta cifra se ha podido <a href="#acierta">comprobar con fechas pasadas</a>.</dd>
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
              <dd class="que">{{ describirTamano(a()) }}</dd>
            </div>
            <div>
              <dt>Números de catálogo</dt>
              <dd>{{ a().principal.norad }} y {{ a().otro.norad }}</dd>
              <dd class="que">El otro objeto es: {{ tipo(a()) }}.</dd>
            </div>
          </dl>
          @if (grupo() === 'maniobra' || grupo() === 'vigilar') {
            <div class="mas">
              @if (maniobra(); as m) {
                <div class="simulada">
                  <h3>Qué maniobra bastaría</h3>
                  @if (m.plan; as p) {
                    <dl>
                      <div>
                        <dt>Sin tocar nada</dt>
                        <dd>{{ unoEntre(a().probabilidad) }}</dd>
                      </div>
                      <div>
                        <dt>Con la maniobra</dt>
                        <dd>{{ p.distanciaKm === null ? 'ya no se acercan' : unoEntre(p.probabilidad) }}</dd>
                      </div>
                    </dl>
                  }
                  @for (frase of describirPlan(m); track frase) {
                    <p>{{ frase }}</p>
                  }
                  <p class="nota">Es una simulación: supone que el satélite puede maniobrar y que lo hace a la perfección.</p>
                </div>
              }
              @if (conCamino()) {
                <div class="noche en-globo">
                  @defer (on viewport) {
                    <app-esfera [cruce]="a().id" (hayCamino)="conCamino.set($event)" />
                  } @placeholder {
                    <svg class="disco" viewBox="0 0 500 500" aria-hidden="true"><circle cx="250" cy="250" r="216" /></svg>
                  }
                  <div>
                    <h3>Dónde se cruzan</h3>
                    <p>
                      El anillo es <span translate="no">{{ a().principal.nombre }}</span> y el punto, <span translate="no">{{ a().otro.nombre }}</span
                      >. A esta escala parece que se tocan: pasarán a {{ distancia(a().distanciaKm) }}.
                    </p>
                    <p><a [href]="'globo.html#' + a().id">Ver el cruce en el globo</a>, con el mapa, para moverlo y girarlo.</p>
                  </div>
                </div>
              }
            </div>
          }
        </div>
      }
    </details>
  `,
})
export class FilaPareja {
  readonly pareja = input.required<Pareja>();
  readonly ahora = input.required<number>();
  readonly maniobra = input<Maniobra>();
  readonly hayAnterior = input(true);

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
  protected readonly describirPlan = describirPlan;
  protected readonly describirTamano = describirTamano;
  protected readonly tipo = tipo;

  protected readonly porcentajeDeCerca = computed(() => enCien(this.a().cerca));

  protected readonly vistas = inject(Vistas);
  protected readonly abierta = signal(false);
  protected readonly a = computed(() => this.pareja().peor);
  /** Si la pasada no trae el camino de este cruce, no se enseña un globo vacío. */
  protected readonly conCamino = linkedSignal({source: () => this.a().id, computation: () => true});
  protected readonly grupo = computed(() => grupoDe(this.a()));
  protected readonly dudosa = computed(() => this.grupo() === 'maniobra' && tamanoSupuesto(this.a()));
  protected readonly vista = computed(() => this.vistas.tiene(this.a()));
  protected readonly falta = computed(() => duracion(Date.parse(this.a().tca) - this.ahora()));
  protected readonly otras = computed(() => this.pareja().resto.map((c) => `${fechaLarga(c.tca)} (${distancia(c.distanciaKm)})`).join('; '));
}
