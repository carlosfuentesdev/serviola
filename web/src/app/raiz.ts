import {afterNextRender, Component, computed, DestroyRef, inject, Injector, linkedSignal, signal} from '@angular/core';
import {Acierta} from './acierta';
import {Campo} from './campo';
import {type Alerta, type Bandeja, type Intento, leerBandeja, leerDescartadas, leerIntento} from './datos';
import {Esfera} from './esfera';
import {Evaluacion} from './evaluacion';
import {FilaPareja} from './fila';
import {Horizonte} from './horizonte';
import {Metodo} from './metodo';
import {Minuto} from './minuto';
import {Signo} from './signo';
import {cifra, distancia, duracion, fechaLarga, frescura, type Grupo, grupoDe, type Pareja, parejas, plural, titular, unoEntre} from './texto';
import {Vistas} from './vistas';

const DE_UNA_VEZ = 15;

@Component({
  selector: 'app-raiz',
  imports: [Acierta, Campo, Esfera, Evaluacion, FilaPareja, Horizonte, Metodo, Minuto, Signo],
  template: `
    <header class="noche">
      <p class="pruebas ancho"><strong>Versión en pruebas.</strong> No sirve para operar satélites: usa datos públicos, con errores de hasta muchos kilómetros.</p>
      <div class="cabecera ancho">
        <a class="marca" href="#hoy"><img src="icono.svg" alt="" width="28" height="28" /> Serviola</a>
        <nav aria-label="Secciones">
          <a href="#minuto">En un minuto</a>
          <a href="#bandeja">La bandeja</a>
          <a href="#acierta">¿Acierta?</a>
          <a href="#como">Método</a>
        </nav>
      </div>
    </header>
    <main id="hoy">
      @if (fallo()) {
        <div class="noche portada">
          <div class="ancho">
            <h1>No se han podido cargar las alertas</h1>
            <p>Puede ser la conexión. <button type="button" class="boton" (click)="cargar()">Volver a intentarlo</button></p>
          </div>
        </div>
      } @else if (bandeja(); as b) {
        <div class="noche portada">
          <div class="ancho reparto-portada">
            <div>
              <h1>{{ titular() }}</h1>
              <p class="entradilla">
                Son los que tendrán en siete días, a menos de 5 km, los {{ b.cribado.vigilados }} satélites españoles que el catálogo da por activos.
                @if (estado() !== 'caducada') {
                  Cada punto es uno.
                }
              </p>
              @if (estado() !== 'caducada') {
                <app-campo [cuantos]="cuantos()" [pasados]="b.alertas.length - sinPasar().length" />
              }
              <p class="frescura" [class.vieja]="estado() !== 'al-dia'">
                Datos del {{ fechaLarga(b.pasada) }}, de hace {{ edad() }}.
                @if (estado() === 'vieja') {
                  <strong>Son antiguos:</strong> lo normal es renovarlos dos veces al día.
                }
                @if (intento()?.motivo) {
                  El último intento, el {{ fechaLarga(intento()!.momento) }}, se quedó sin datos nuevos.
                }
              </p>
            </div>
            @if (estado() !== 'caducada' && urgente(); as a) {
              <figure class="urgente">
                @defer (on idle) {
                  <app-esfera [cruce]="a.id" (hayCamino)="conCamino.set($event)" />
                } @placeholder {
                  <svg class="disco" viewBox="0 0 500 500" aria-hidden="true"><circle cx="250" cy="250" r="216" /></svg>
                }
                <figcaption>
                  <h2>El cruce más urgente</h2>
                  <p class="nombres" translate="no">{{ a.principal.nombre }} <span translate="yes">con</span> {{ a.otro.nombre }}</p>
                  <dl>
                    <div>
                      <dt>Faltan</dt>
                      <dd>{{ falta() }}</dd>
                    </div>
                    <div>
                      <dt>Pasarán a</dt>
                      <dd>{{ distancia(a.distanciaKm) }}</dd>
                    </div>
                    <div>
                      <dt>Probabilidad de choque</dt>
                      <dd>{{ unoEntre(a.probabilidad) }}</dd>
                    </div>
                  </dl>
                  <p>
                    @if (conCamino()) {
                      El anillo es el satélite español y el punto, el otro. A esta escala parece que se tocan.
                    }
                    <a [href]="grupoDe(a) === 'maniobra' ? '#g-maniobra' : '#g-vigilar'">Ver por qué</a>
                    @if (conCamino()) {
                      · <a [href]="'globo.html#' + a.id">Globo completo</a>
                    }
                  </p>
                </figcaption>
              </figure>
            }
          </div>
        </div>
        <div class="amanece"></div>

        <app-minuto [bandeja]="b" [urgente]="estado() === 'caducada' ? undefined : urgente()" />

        <div id="bandeja" class="ancho">
          @if (estado() === 'caducada') {
            <p class="vacio">La bandeja se retira cuando los datos pasan de cuatro días, porque las alertas caducan. Volverá con la próxima pasada.</p>
          } @else {
            <h2 class="gran">La bandeja de los próximos siete días</h2>
            <p class="intro">Los cruces que no se han descartado, por urgencia y con su motivo. {{ resumen() }}</p>
            <app-horizonte [parejas]="todas()" [desde]="ahora()" [hasta]="hasta()" />

            <div class="filtro">
              <label for="satelite">Satélite</label>
              <select id="satelite" (change)="satelite.set($any($event.target).value)">
                <option value="">Todos los que tienen alertas ({{ satelites().length }})</option>
                @for (nombre of satelites(); track nombre) {
                  <option [value]="nombre">{{ nombre }}</option>
                }
              </select>
            </div>

            <section class="grupo maniobra" [class.tranquila]="!maniobra().length" aria-labelledby="g-maniobra">
              <h2 id="g-maniobra"><app-signo grupo="maniobra" /> Preparar una maniobra <span class="cuenta">{{ maniobra().length }}</span></h2>
              @if (maniobra().length) {
                <p>La probabilidad pasa de 1 entre 10.000. Es lo que convendría <strong>si este satélite pudiera maniobrar</strong>: muchos pequeños no llevan motor.</p>
                <p class="columnas" aria-hidden="true"><span>Satélite y con qué se cruza</span><span>Cuándo</span><span>Probabilidad de choque</span><span>Distancia</span></p>
                <ul class="filas">
                  @for (p of maniobra(); track p.clave) {
                    <li><app-fila [pareja]="p" [ahora]="ahora()" [hayAnterior]="hayAnterior()" [maniobra]="planes().get(p.peor.id)" /></li>
                  }
                </ul>
              } @else {
                <p>Ninguna ahora mismo. Aquí salen las que pasan de 1 entre 10.000.</p>
              }
            </section>

            <section class="grupo vigilar" aria-labelledby="g-vigilar">
              <h2 id="g-vigilar"><app-signo grupo="vigilar" /> Vigilar <span class="cuenta">{{ vigilar().length }}</span></h2>
              <p>No llegan a ese nivel, pero podrían. Los mismos dos objetos se cruzan a veces en varias vueltas seguidas, y aquí cuentan una vez.</p>
              <p class="columnas" aria-hidden="true"><span>Satélite y con qué se cruza</span><span>Cuándo</span><span>Probabilidad de choque</span><span>Distancia</span></p>
              <ul class="filas">
                @for (p of vigilar().slice(0, verVigilar()); track p.clave) {
                  <li><app-fila [pareja]="p" [ahora]="ahora()" [hayAnterior]="hayAnterior()" /></li>
                } @empty {
                  <li class="vacio">Ninguna ahora mismo.</li>
                }
              </ul>
              @if (vigilar().length > verVigilar()) {
                <button type="button" class="boton" (click)="verVigilar.set(verVigilar() + 30)">Ver más ({{ vigilar().length - verVigilar() }})</button>
              }
            </section>

            <section class="grupo sin-datos" aria-labelledby="g-sin">
              <h2 id="g-sin"><app-signo grupo="sinDatos" /> Aún no se puede saber <span class="cuenta">{{ sinDatos().length }}</span></h2>
              <p>
                Casi todas están a varios días. El error de los datos es mayor que la distancia prevista, así que la probabilidad sale baja sin que eso
                tranquilice. Al acercarse el cruce, pasan a otro grupo. También están aquí las que se cruzan tan despacio que el cálculo habitual no vale.
              </p>
              @if (verSinDatos()) {
                <ul class="filas">
                  @for (p of sinDatos().slice(0, verSinDatos()); track p.clave) {
                    <li><app-fila [pareja]="p" [ahora]="ahora()" [hayAnterior]="hayAnterior()" /></li>
                  }
                </ul>
              }
              @if (sinDatos().length > verSinDatos()) {
                <button type="button" class="boton" (click)="verSinDatos.set(verSinDatos() + 30)">
                  {{ verSinDatos() ? 'Ver más (' + (sinDatos().length - verSinDatos()) + ')' : 'Verlas' }}
                </button>
              }
            </section>

            <section class="grupo descartar" aria-labelledby="g-descartar">
              <h2 id="g-descartar"><app-signo grupo="descartar" /> Descartadas
                @if (descartadas()) {
                  <span class="cuenta">{{ cifra(parejasDescartadas().length) }}</span>
                }
              </h2>
              <p>{{ cifra(b.propuestas.DESCARTAR ?? 0) }} cruces que pasan cerca, pero a distinta altura o con margen de sobra. Cada uno guarda su motivo.</p>
              @if (descartadas()) {
                <ul class="filas">
                  @for (p of parejasDescartadas().slice(0, verDescartadas()); track p.clave) {
                    <li><app-fila [pareja]="p" [ahora]="ahora()" [hayAnterior]="hayAnterior()" /></li>
                  }
                </ul>
                @if (parejasDescartadas().length > verDescartadas()) {
                  <button type="button" class="boton" (click)="verDescartadas.set(verDescartadas() + 30)">
                    Ver más ({{ cifra(parejasDescartadas().length - verDescartadas()) }})
                  </button>
                }
              } @else {
                <button type="button" class="boton" (click)="cargarDescartadas()">Verlas</button>
                @if (falloDescartadas()) {
                  <p role="status">No se han podido cargar. Vuelve a intentarlo.</p>
                }
              }
            </section>
          }
          <app-acierta [bandeja]="b" />
          <app-evaluacion />
          <app-metodo [bandeja]="b" />
        </div>
      } @else {
        <p class="espera noche" role="status">Cargando las alertas…</p>
      }
    </main>
    <footer class="pie ancho">
      <p>
        <a href="https://github.com/carlosfuentesdev/serviola">Código</a>
        <a href="https://github.com/carlosfuentesdev/serviola/raw/main/docs/memoria/memoria.pdf">Memoria del proyecto (PDF)</a>
        <a href="https://github.com/carlosfuentesdev/serviola/blob/main/docs/decisiones.md">Decisiones</a>
      </p>
      <p>Un proyecto de <a href="https://portfolio.thenapply.dev">Carlos Fuentes Navarro</a></p>
    </footer>
  `,
})
export class Raiz {
  protected readonly cifra = cifra;
  protected readonly distancia = distancia;
  protected readonly fechaLarga = fechaLarga;
  protected readonly grupoDe = grupoDe;
  protected readonly unoEntre = unoEntre;

  protected readonly bandeja = signal<Bandeja | null>(null);
  protected readonly intento = signal<Intento | null>(null);
  protected readonly descartadas = signal<Alerta[] | null>(null);
  protected readonly fallo = signal(false);
  protected readonly falloDescartadas = signal(false);
  protected readonly ahora = signal(Date.now());
  protected readonly satelite = signal('');
  protected readonly verVigilar = signal(DE_UNA_VEZ);
  protected readonly verSinDatos = signal(0);
  protected readonly verDescartadas = signal(DE_UNA_VEZ);

  private readonly vistas = inject(Vistas);
  private readonly injector = inject(Injector);

  protected readonly estado = computed(() => frescura(this.bandeja()!.pasada, this.ahora()));
  protected readonly edad = computed(() => duracion(this.ahora() - Date.parse(this.bandeja()!.pasada)));
  protected readonly hasta = computed(() => Date.parse(this.bandeja()!.pasada) + 7 * 86_400_000);

  protected readonly sinPasar = computed(() => (this.bandeja()?.alertas ?? []).filter((a) => Date.parse(a.tca) > this.ahora()));
  protected readonly satelites = computed(() =>
    [...new Set(this.sinPasar().map((a) => a.principal.nombre))].sort((x, y) => x.localeCompare(y, 'es')),
  );
  protected readonly futuras = computed(() => this.delSatelite(this.sinPasar()));

  /** Primero se juntan las parejas y después se reparten: así cada una sale una sola vez, donde es más urgente. */
  protected readonly todas = computed(() => parejas(this.futuras()));
  private readonly grupos = computed(() => Map.groupBy(this.todas(), (p) => grupoDe(p.peor)));
  protected readonly maniobra = computed(() => this.grupos().get('maniobra') ?? []);
  protected readonly vigilar = computed(() => this.grupos().get('vigilar') ?? []);
  protected readonly sinDatos = computed(() => this.grupos().get('sinDatos') ?? []);
  protected readonly planes = computed(() => new Map((this.bandeja()?.maniobras ?? []).map((m) => [m.alerta, m])));
  protected readonly hayAnterior = computed(() => (this.bandeja()?.registro.pasadas ?? 0) > 0);
  protected readonly parejasDescartadas = computed(() =>
    parejas(this.delSatelite((this.descartadas() ?? []).filter((a) => Date.parse(a.tca) > this.ahora()))),
  );

  /** El titular y su resumen son de todos los satélites, aunque la lista enseñe uno. */
  private readonly deTodos = computed(() => Map.groupBy(parejas(this.sinPasar()), (p) => grupoDe(p.peor)));

  /** En la portada se cuentan cruces, que es lo que dice el titular. En la lista, parejas. */
  protected readonly cuantos = computed((): Record<Grupo, number> => {
    const cruces = Map.groupBy(this.sinPasar(), grupoDe);
    const n = (g: Grupo) => cruces.get(g)?.length ?? 0;
    return {maniobra: n('maniobra'), vigilar: n('vigilar'), sinDatos: n('sinDatos'), descartar: this.bandeja()?.propuestas.DESCARTAR ?? 0};
  });

  protected readonly urgente = computed(() => (this.deTodos().get('maniobra') ?? this.deTodos().get('vigilar'))?.[0]?.peor);
  /** Si la pasada no trae el camino del más urgente, sale la Tierra sola y sin prometer nada. */
  protected readonly conCamino = linkedSignal({source: () => this.urgente()?.id, computation: () => true});
  protected readonly falta = computed(() => duracion(Date.parse(this.urgente()!.tca) - this.ahora()));

  protected readonly titular = computed(() =>
    this.estado() === 'caducada'
      ? 'Sin alertas recientes'
      : titular(this.bandeja()!.cribado.acercamientos, this.cuantos().maniobra),
  );

  protected readonly resumen = computed(() => {
    const urgentes: Pareja[] = [...(this.deTodos().get('maniobra') ?? []), ...(this.deTodos().get('vigilar') ?? [])];
    const vigilar = this.deTodos().get('vigilar')?.length ?? 0;
    const cuantas = vigilar ? `Conviene vigilar ${plural(vigilar, 'pareja', 'parejas')}.` : 'No hay ninguna que vigilar.';
    const quedan = urgentes.filter((p) => !this.vistas.tiene(p.peor)).length;
    if (quedan === urgentes.length) return cuantas;
    return `${cuantas} ${quedan ? `Te quedan ${cifra(quedan)} por mirar, de ${cifra(urgentes.length)}.` : 'Ya has mirado todo lo importante.'}`;
  });

  constructor() {
    const reloj = setInterval(() => this.ahora.set(Date.now()), 60_000);
    inject(DestroyRef).onDestroy(() => clearInterval(reloj));
    void this.cargar();
  }

  protected async cargar(): Promise<void> {
    this.fallo.set(false);
    try {
      const [bandeja, intento] = await Promise.all([leerBandeja(), leerIntento()]);
      this.intento.set(intento);
      this.bandeja.set(bandeja);
      // Al abrir un enlace a una sección, el navegador la busca antes de que exista.
      afterNextRender(() => document.getElementById(location.hash.slice(1))?.scrollIntoView(), {injector: this.injector});
    } catch (error) {
      console.warn(error);
      this.fallo.set(true);
    }
  }

  protected async cargarDescartadas(): Promise<void> {
    this.falloDescartadas.set(false);
    try {
      this.descartadas.set(await leerDescartadas());
    } catch (error) {
      console.warn(error);
      this.falloDescartadas.set(true);
    }
  }

  private delSatelite(alertas: Alerta[]): Alerta[] {
    const nombre = this.satelite();
    return nombre ? alertas.filter((a) => a.principal.nombre === nombre) : alertas;
  }
}
