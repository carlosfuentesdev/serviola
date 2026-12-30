import {Component, computed, input} from '@angular/core';
import type {Alerta, Bandeja} from './datos';
import {cifra, distancia, fechaLarga, plural} from './texto';

/** Para quien llega sin saber nada: el problema, lo de hoy, lo medido y cómo está hecho. */
@Component({
  selector: 'app-minuto',
  template: `
    <section id="minuto" class="minuto ancho" aria-labelledby="t-minuto">
      <div>
        <h2 id="t-minuto">En un minuto</h2>
        <p class="lema">Un serviola es el marinero que vigila desde la proa y avisa de lo que se acerca. Este vigila satélites.</p>
      </div>
      <dl>
        <div>
          <dt>El problema</dt>
          <dd>
            Quien opera un satélite recibe muchos más avisos de choque de los que puede revisar, y casi ninguno exige moverse. Serviola los ordena por urgencia y explica
            cada propuesta.
          </dd>
        </div>
        <div>
          <dt>Lo de hoy</dt>
          <dd>
            Se han comparado {{ cifra(bandeja().cribado.parejas) }} parejas de objetos. En siete días hay {{ plural(bandeja().cribado.acercamientos, 'acercamiento', 'acercamientos') }} a
            menos de 5 km de un satélite español, y {{ cifra(descartados()) }} se descartan con su motivo.
            @if (urgente(); as a) {
              Lo más urgente es el cruce de <span translate="no">{{ a.principal.nombre }}</span> con <span translate="no">{{ a.otro.nombre }}</span
              >, el {{ fechaLarga(a.tca) }}: se prevé que pasen a {{ distancia(a.distanciaKm) }}. <a href="#bandeja">Ver la bandeja</a>
            }
          </dd>
        </div>
        <div>
          <dt>Lo medido</dt>
          <dd>
            @if (semana(); as t) {
              Encuentra {{ cifra(t.encontrados) }} de los {{ cifra(t.deSocratesComparables) }} cruces comparables de la lista pública de referencia.
            }
            Un día antes, adivina mejor que la distancia cuáles acabarán cerca. Y con avisos reales de la ESA, ningún modelo propio demuestra mejorar al último aviso: también se
            cuenta. <a href="#acierta">Ver las pruebas</a>
          </dd>
        </div>
        <div>
          <dt>Por dentro</dt>
          <dd>
            Java y Spring Batch calculan, Python evalúa y Angular lo enseña. Se renueva dos veces al día sin ningún servidor encendido.
            <a href="https://github.com/carlosfuentesdev/serviola">Código</a> y
            <a href="https://github.com/carlosfuentesdev/serviola/raw/main/docs/memoria/memoria.pdf">memoria del proyecto (PDF)</a>
          </dd>
        </div>
      </dl>
    </section>
  `,
})
export class Minuto {
  readonly bandeja = input.required<Bandeja>();
  readonly urgente = input<Alerta>();
  protected readonly cifra = cifra;
  protected readonly plural = plural;
  protected readonly fechaLarga = fechaLarga;
  protected readonly distancia = distancia;
  protected readonly descartados = computed(() => this.bandeja().propuestas.DESCARTAR ?? 0);
  protected readonly semana = computed(() => this.bandeja().examen?.tramos.find((t) => t.horas === 168));
}
