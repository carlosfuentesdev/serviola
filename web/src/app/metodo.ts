import {Component, input} from '@angular/core';
import type {Bandeja} from './datos';
import {cifra} from './texto';

@Component({
  selector: 'app-metodo',
  template: `
    <section id="como" class="texto" aria-labelledby="t-como">
      <h2 id="t-como">Cómo funciona</h2>
      <ol class="pasos">
        <li><strong>Descarga</strong> dos veces al día las órbitas públicas de {{ cifra(bandeja().cribado.objetos) }} objetos: satélites, restos de cohetes y basura espacial.</li>
        <li>
          <strong>Busca</strong> cuáles pasarán a menos de 5 km de un satélite español. Hoy ha revisado {{ cifra(bandeja().cribado.parejas) }} parejas en
          {{ cifra(bandeja().cribado.segundos) }} segundos.
        </li>
        <li><strong>Calcula</strong> la probabilidad de choque con la distancia, el error de los datos y el tamaño de los objetos.</li>
        <li><strong>Propone</strong> con umbrales fijos. El de maniobra, 1 entre 10.000, es el que cita un <a href="https://arxiv.org/abs/2008.03069">artículo de la ESA</a>.</li>
      </ol>

      <h3>Lo que no hace</h3>
      <ul>
        <li>No sirve para operar satélites, ni es un consejo a ningún operador. Quien opera uno tiene datos mejores.</li>
        <li>El error de los datos se ha medido con cuatro meses de catálogos, de julio a noviembre de 2026, pero solo de satélites. Para restos y cohetes se supone el mismo.</li>
        <li>El tamaño de muchos objetos no se conoce. Cada alerta dice si el suyo sale del catálogo, es una estimación o se ha supuesto.</li>
        <li>Los satélites de Starlink maniobran solos y los datos públicos los sitúan mal. Muchas alertas con ellos se resuelven sin que nadie haga nada.</li>
        <li>Faltan los satélites geoestacionarios, que se cruzan demasiado despacio para este cálculo, y en torno al 2 % de los avisos de la lista de referencia.</li>
      </ul>
      <p>
        Datos de órbitas y catálogo: <a href="https://celestrak.org">CelesTrak</a>. Tamaño de los objetos:
        <a href="https://planet4589.org/space/gcat">GCAT, de J. McDowell</a> (<a href="https://creativecommons.org/licenses/by/4.0/deed.es">CC BY 4.0</a>). Aquí solo se publican resultados propios. Método
        <code>{{ bandeja().metodo }}</code>, calculado con <a href="https://www.orekit.org">Orekit</a>.
      </p>
    </section>
  `,
})
export class Metodo {
  readonly bandeja = input.required<Bandeja>();
  protected readonly cifra = cifra;
}
