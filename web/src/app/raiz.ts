import {afterNextRender, Component, computed, DestroyRef, inject, Injector, signal} from '@angular/core';
import {Acierta} from './acierta';
import {type Alerta, type Bandeja, type Intento, leerBandeja, leerDescartadas, leerIntento} from './datos';
import {Evaluacion} from './evaluacion';
import {FilaPareja} from './fila';
import {Horizonte} from './horizonte';
import {Metodo} from './metodo';
import {cifra, duracion, fecha, frescura, grupoDe, type Pareja, parejas, plural, titular} from './texto';
import {Vistas} from './vistas';

const DE_UNA_VEZ = 15;

@Component({
  selector: 'app-raiz',
  imports: [Acierta, Evaluacion, FilaPareja, Horizonte, Metodo],
  template: `
    <header>
      <p class="pruebas"><strong>Versión en pruebas.</strong> No sirve para operar satélites: usa datos públicos, con errores de hasta muchos kilómetros.</p>
      <div class="cabecera">
        <a class="marca" href="#hoy">Serviola</a>
        <nav aria-label="Secciones">
          <a href="#hoy">Hoy</a>
          <a href="#acierta">¿Acierta?</a>
          <a href="#como">Cómo funciona</a>
        </nav>
      </div>
    </header>
    <main id="hoy">
      @if (fallo()) {
        <h1>No se han podido cargar las alertas</h1>
        <p>Puede ser la conexión. <button type="button" class="boton" (click)="cargar()">Volver a intentarlo</button></p>
      } @else if (bandeja(); as b) {
        <h1>{{ titular() }}</h1>
        <p class="entradilla">
          Son los que tendrán en siete días, a menos de 5 km, los {{ b.cribado.vigilados }} satélites españoles que el catálogo da por activos. Aquí están
          ordenados por urgencia, con el motivo.
          @if (estado() !== 'caducada') {
            {{ resumen() }}
          }
        </p>
        <p class="frescura" [class.vieja]="estado() !== 'al-dia'">
          Datos del {{ fecha(b.pasada) }}, de hace {{ edad() }}.
          @if (estado() === 'vieja') {
            <strong>Son antiguos:</strong> lo normal es renovarlos dos veces al día.
          }
          @if (intento()?.motivo) {
            El último intento, el {{ fecha(intento()!.momento) }}, se quedó sin datos nuevos.
          }
        </p>
        @if (estado() === 'caducada') {
          <p class="vacio">La bandeja se retira cuando los datos pasan de cuatro días, porque las alertas caducan. Volverá con la próxima pasada.</p>
        } @else {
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

          <section class="grupo maniobra" aria-labelledby="g-maniobra">
            <h2 id="g-maniobra">Preparar una maniobra <span class="cuenta">{{ maniobra().length }}</span></h2>
            <p>La probabilidad pasa de 1 entre 10.000. Es lo que convendría <strong>si este satélite pudiera maniobrar</strong>: muchos pequeños no llevan motor.</p>
            <p class="columnas" aria-hidden="true"><span>Satélite y con qué se cruza</span><span>Cuándo</span><span>Probabilidad de choque</span><span>Distancia</span></p>
            <ul class="filas">
              @for (p of maniobra(); track p.clave) {
                <li><app-fila [pareja]="p" [ahora]="ahora()" [hayAnterior]="hayAnterior()" [maniobra]="planes().get(p.peor.id)" /></li>
              } @empty {
                <li class="vacio">Ninguna ahora mismo.</li>
              }
            </ul>
          </section>

          <section class="grupo vigilar" aria-labelledby="g-vigilar">
            <h2 id="g-vigilar">Vigilar <span class="cuenta">{{ vigilar().length }}</span></h2>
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
            <h2 id="g-sin">Aún no se puede saber <span class="cuenta">{{ sinDatos().length }}</span></h2>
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
            <h2 id="g-descartar">Descartadas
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
      } @else {
        <p class="espera" role="status">Cargando las alertas…</p>
      }
    </main>
    <footer class="pie">
      <p>
        <a href="https://github.com/carlosfuentesdev/serviola">Código</a>
        <a href="https://github.com/carlosfuentesdev/serviola/blob/main/docs/decisiones.md">Decisiones</a>
        <a href="https://portfolio.thenapply.dev">Carlos Fuentes Navarro</a>
      </p>
      <p>Un serviola es el marinero que vigila desde la proa.</p>
    </footer>
  `,
})
export class Raiz {
  protected readonly cifra = cifra;
  protected readonly fecha = fecha;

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

  private readonly sinPasar = computed(() => (this.bandeja()?.alertas ?? []).filter((a) => Date.parse(a.tca) > this.ahora()));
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

  protected readonly titular = computed(() =>
    this.estado() === 'caducada'
      ? 'Sin alertas recientes'
      : titular(this.bandeja()!.cribado.acercamientos, this.deTodos().get('maniobra')?.length ?? 0),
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
