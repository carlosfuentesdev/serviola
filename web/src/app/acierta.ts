import {Component, input} from '@angular/core';
import type {Bandeja} from './datos';
import {type Margen, Margenes} from './margenes';
import {cifra, distancia, duracion, fechaLarga, plural} from './texto';

/** De `docs/hoy/resultado.json`, a un día. Una prueba comprueba que coinciden. */
export const EXAMEN: Margen[] = [
  {nombre: 'La probabilidad de acabar a menos de 1 km', valor: 0.299, ic: [0.214, 0.367]},
  {nombre: 'Un modelo aprendido con los mismos datos', valor: 0.258, ic: [0.181, 0.326]},
  {nombre: 'La probabilidad de choque', valor: -0.109, ic: [-0.216, -0.027]},
];

/** Contra qué se comprueba lo que dice la bandeja, siempre con el total a la vista. */
@Component({
  selector: 'app-acierta',
  imports: [Margenes],
  template: `
    <section id="acierta" class="texto" aria-labelledby="t-acierta">
      <h2 id="t-acierta">¿Acierta?</h2>
      @if (bandeja().examen; as e) {
        <h3>{{ frenteALaLista(e) }}</h3>
        <p>
          <a href="https://celestrak.org/SOCRATES/">SOCRATES</a> publica los acercamientos previstos para la semana. Solo se comparan aquellos en los que los dos
          objetos tenían los mismos datos allí y aquí: hoy, {{ cifra(e.objetosIguales) }} de {{ cifra(e.objetos) }} objetos. El resto no dice nada del método, porque
          parte de datos de otra hora.
        </p>
        <div class="tabla" tabindex="0" role="region" aria-label="Comparación con SOCRATES">
          <table>
            <thead>
              <tr>
                <th scope="col">Plazo</th>
                <th scope="col">En la lista</th>
                <th scope="col">Comparables</th>
                <th scope="col">Encontrados</th>
                <th scope="col">De más</th>
              </tr>
            </thead>
            <tbody>
              @for (t of e.tramos; track t.horas) {
                <tr>
                  <th scope="row">{{ duracion(t.horas * 3600000) }}</th>
                  <td>{{ cifra(t.deSocrates) }}</td>
                  <td>{{ cifra(t.deSocratesComparables) }}</td>
                  <td>{{ cifra(t.encontrados) }}</td>
                  <td>{{ cifra(t.deMas) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <p class="nota">
          El plazo cuenta desde el {{ fechaLarga(e.desde) }}.
          @if (diferencia(e); as d) {
            Donde coinciden, la diferencia típica de distancia es de {{ d }}.
          }
        </p>
      } @else {
        <h3>Frente a la lista de referencia</h3>
        <p>En la última pasada no se pudo descargar la lista de <a href="https://celestrak.org/SOCRATES/">SOCRATES</a>, así que hoy no hay comparación.</p>
      }

      <h3>Con fechas pasadas, adivina mejor que la distancia cuáles acabarán cerca</h3>
      <p>
        Se parte de una foto diaria del catálogo. Las de cuatro meses, de julio a noviembre de 2026, sirven para medir el error. Con las seis semanas siguientes se ha
        reconstruido qué se habría dicho de 13.381 cruces y cómo quedaron. La precisión media dice
        cuánto de lo que se pone delante acaba de verdad a menos de 1 km.
      </p>
      <app-margenes [margenes]="EXAMEN" referencia="la distancia" />
      <p class="nota">Puntos de precisión media ganados o perdidos un día antes del cruce. La raya es el margen del 95&nbsp;%.</p>
      <details class="cifras-tabla">
        <summary>Las cifras, a uno y a tres días</summary>
        <div class="tabla" tabindex="0" role="region" aria-label="Examen con fechas pasadas">
        <table>
          <thead>
            <tr>
              <th scope="col">Se ordena por</th>
              <th scope="col">Un día antes</th>
              <th scope="col">Tres días antes</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <th scope="row">La distancia prevista</th>
              <td>23,4 %</td>
              <td>11,3 %</td>
            </tr>
            <tr>
              <th scope="row">La probabilidad de acabar a menos de 1 km</th>
              <td>53,3 %</td>
              <td>28,9 %</td>
            </tr>
            <tr>
              <th scope="row">La probabilidad de choque</th>
              <td>12,5 %</td>
              <td>10,2 %</td>
            </tr>
          </tbody>
        </table>
        </div>
      </details>
      <p>
        El modelo aprendido queda igual o por debajo de la probabilidad calculada con física, así que no se usa: complicaría el método sin mejorarlo.
      </p>
      <p>
        La probabilidad de choque sale peor porque cuenta el tamaño, que no influye en lo cerca que pasan. Aun así, la bandeja ordena por ella, porque para decidir sí
        importa. Ese orden no se puede comprobar: por suerte, no hay choques con los que compararlo. Por eso cada ficha da también la otra.
        <a href="https://github.com/carlosfuentesdev/serviola/blob/main/docs/hoy/informe.md">Informe completo</a>
      </p>

      <h3>Lo dicho se guarda antes de que ocurra</h3>
      <p>
        Cada previsión se apunta en un <a href="https://github.com/carlosfuentesdev/serviola/tree/bitacora">registro público</a> al que solo se puede añadir.
        Cuando el cruce pasa, se compara con la última estimación. No es lo que pasó de verdad, que solo saben los operadores.
      </p>
      @if (bandeja().aciertos.length) {
        <div class="tabla" tabindex="0" role="region" aria-label="Previsiones cerradas">
          <table>
            <thead>
              <tr>
                <th scope="col">Con antelación de</th>
                <th scope="col">Cruces cerrados</th>
                <th scope="col">Ya anunciados</th>
                <th scope="col">Error típico</th>
                <th scope="col">Acabaron a menos de 1 km</th>
                <th scope="col">De esos, avisados</th>
                <th scope="col">De esos, descartados</th>
              </tr>
            </thead>
            <tbody>
              @for (a of bandeja().aciertos; track a.horas) {
                <tr>
                  <th scope="row">{{ duracion(a.horas * 3600000) }}</th>
                  <td>{{ cifra(a.cerradas) }}</td>
                  <td>{{ cifra(a.anunciadas) }}</td>
                  <td>{{ a.errorMedianoKm === null ? 'sin datos' : distancia(a.errorMedianoKm) }}</td>
                  <td>{{ cifra(a.cercanas) }}</td>
                  <td>{{ cifra(a.cercanasAvisadas) }}</td>
                  <td>{{ cifra(a.cercanasDescartadas) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <p class="vacio">El registro empezó hace poco y aún no ha pasado ningún cruce previsto con un día de antelación. Los resultados saldrán aquí.</p>
      }
      @if (bandeja().registro.primera; as primera) {
        <p>
          Lleva {{ plural(bandeja().registro.pasadas, 'pasada', 'pasadas') }} desde el {{ fechaLarga(primera) }} y
          {{ plural(bandeja().registro.predicciones, 'previsión', 'previsiones') }}, sin contar la de hoy.
        </p>
      }
    </section>
  `,
})
export class Acierta {
  readonly bandeja = input.required<Bandeja>();
  protected readonly EXAMEN = EXAMEN;
  protected readonly cifra = cifra;
  protected readonly distancia = distancia;
  protected readonly duracion = duracion;
  protected readonly fechaLarga = fechaLarga;
  protected readonly plural = plural;

  /** El título da la cifra de cada pasada: no siempre se encuentran todos. */
  protected frenteALaLista(examen: NonNullable<Bandeja['examen']>): string {
    const semana = examen.tramos.find((t) => t.horas === 168);
    return semana
      ? `Encuentra ${cifra(semana.encontrados)} de los ${cifra(semana.deSocratesComparables)} cruces comparables de la lista de referencia`
      : 'Frente a la lista de referencia';
  }

  protected diferencia(examen: NonNullable<Bandeja['examen']>): string | null {
    const metros = examen.tramos.find((t) => t.horas === 168)?.distanciaMedianaM ?? null;
    return metros === null ? null : distancia(metros / 1000);
  }
}
