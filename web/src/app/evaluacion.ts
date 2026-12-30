import {Component, computed, signal} from '@angular/core';
import {leerCasos, leerEvaluacion, type Caso, type Evaluacion as Resultado} from './datos';
import {type Margen, Margenes} from './margenes';
import {Repeticion} from './repeticion';
import {cifra, porcentaje} from './texto';

/** Lo que sale al comprobar los métodos con acercamientos reales de los que se conoce el último aviso. */
@Component({
  selector: 'app-evaluacion',
  imports: [Margenes, Repeticion],
  template: `
    <section id="evaluacion" class="texto" aria-labelledby="t-evaluacion">
      <h2 id="t-evaluacion">¿Se puede predecir cuáles acabarán mal?</h2>
      @if (resultado(); as r) {
        <p>
          La ESA publicó los avisos reales de {{ cifra(r.datos.eventos) }} acercamientos a sus satélites. La pregunta es si, dos días antes, se adivina cuáles acabarán
          con más de 1 posibilidad entre un millón. De los {{ cifra(r.datos.evaluables) }} que se pueden evaluar, fueron {{ cifra(r.datos.graves) }}.
        </p>
        @if (mejores().length) {
          <p><strong>Sí, algo mejor que fijándose en el último aviso.</strong> Lo demuestra: {{ mejores().join(' y ') }}.</p>
        } @else {
          <p>
            <strong>Nuestros modelos no demuestran hacerlo mejor que fijarse en el último aviso.</strong> Sus cifras son más altas, pero con tan pocos casos graves la
            diferencia puede ser suerte. Por eso la bandeja no los usa.
          </p>
        }
        <app-margenes [margenes]="margenes()" referencia="el último aviso" />
        <p class="nota">Puntos de precisión media ganados o perdidos. La raya es el margen del 95&nbsp;%: si toca la línea vertical, puede ser suerte.</p>
        <details class="cifras-tabla">
          <summary>Las mismas cifras, en una tabla</summary>
          <div class="tabla" tabindex="0" role="region" aria-label="Comparación de modelos">
          <table>
            <thead>
              <tr>
                <th scope="col">Forma de predecir</th>
                <th scope="col">Precisión media</th>
                <th scope="col">Margen del 95 %</th>
              </tr>
            </thead>
            <tbody>
              @for (m of r.modelos; track m.modelo) {
                <tr>
                  <th scope="row">{{ NOMBRES[m.modelo] ?? m.modelo }}</th>
                  <td>{{ porcentaje(m.precision_media) }}</td>
                  <td>del {{ porcentaje(m.precision_media_ic[0]) }} al {{ porcentaje(m.precision_media_ic[1]) }}</td>
                </tr>
              }
            </tbody>
          </table>
          </div>
        </details>
        <p class="nota">
          Precisión media: si se revisan las alertas por orden, qué parte de lo revisado era grave de verdad. Al azar saldría un
          {{ porcentaje(r.datos.graves / r.datos.evaluables) }}.
        </p>
        @if (compensa(); as c) {
          <p>
            Donde sí se nota es al decidir. Si dejar pasar una grave cuesta tanto como {{ cifra(c.coste) }} revisiones, pesar ese coste baja el gasto de
            {{ cifra(redondo(c.opciones[0]!.gasto)) }} a {{ cifra(redondo(c.opciones[1]!.gasto)) }} revisiones por cada mil alertas, frente a usar un nivel fijo.
          </p>
        }
        <p><a href="https://github.com/carlosfuentesdev/serviola/blob/main/docs/evaluacion/informe.md">Informe completo, con lo que no salió bien</a></p>

        <h3>Decide tú</h3>
        <p>
          {{ casos()?.length ?? 24 }} acercamientos reales, sin nombres. Ves lo que se sabía hasta dos días antes y decides. Después, cómo acabó. La mitad acabó mal: están
          escogidos así, porque en la realidad son muchos menos.
        </p>
        @if (casos(); as c) {
          <app-repeticion [casos]="c" />
        } @else {
          <button type="button" class="boton" (click)="empezar()">Empezar</button>
        }
      }
      @if (fallo()) {
        <p role="status">No se han podido cargar los resultados. <button type="button" class="boton" (click)="resultado() ? empezar() : cargar()">Volver a intentarlo</button></p>
      }
      <p class="nota">
        Datos: <a href="https://zenodo.org/records/4463683">ESA, Collision Avoidance Challenge</a> (CC BY 4.0), de 2015 a 2019. Son mucho mejores que los públicos: estas
        cifras no valen para la bandeja.
      </p>
    </section>
  `,
})
export class Evaluacion {
  protected readonly NOMBRES: Record<string, string> = {
    'Línea base': 'Fijarse en el último aviso',
    'Árboles potenciados (scikit-learn)': 'Árboles potenciados',
  };
  protected readonly cifra = cifra;
  protected readonly porcentaje = porcentaje;
  protected readonly redondo = Math.round;

  protected readonly resultado = signal<Resultado | null>(null);
  protected readonly casos = signal<Caso[] | null>(null);
  protected readonly fallo = signal(false);

  protected readonly mejores = computed(() => (this.resultado()?.modelos ?? []).filter((m) => (m.mejora_ic?.[0] ?? 0) > 0).map((m) => m.modelo));
  protected readonly margenes = computed((): Margen[] =>
    (this.resultado()?.modelos ?? []).flatMap((m) => (m.mejora_ic ? [{nombre: m.modelo, valor: m.mejora!, ic: m.mejora_ic}] : [])),
  );
  protected readonly compensa = computed(() => this.resultado()?.decision.find((d) => d.ahorro_ic[0] > 0));

  constructor() {
    void this.cargar();
  }

  protected cargar = () => this.intentar(async () => this.resultado.set(await leerEvaluacion()));
  protected empezar = () => this.intentar(async () => this.casos.set(await leerCasos()));

  private async intentar(tarea: () => Promise<void>): Promise<void> {
    this.fallo.set(false);
    try {
      await tarea();
    } catch (error) {
      console.warn(error);
      this.fallo.set(true);
    }
  }
}
