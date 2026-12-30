import {AxeBuilder} from '@axe-core/playwright';
import {expect, type Page, test as base} from '@playwright/test';
import {bandeja, descartadas, recorrido} from './muestra.ts';

/** Cada prueba falla también si algo rompe la política de seguridad, escribe un error o sale de este servidor. */
const test = base.extend<{pagina: Page}>({
  pagina: async ({page}, usar) => {
    const problemas: string[] = [];
    page.on('console', (m) => m.type() === 'error' && problemas.push(m.text()));
    // Cesium avisa así de lo que dejará de funcionar en otra versión.
    page.on('console', (m) => m.text().includes('has been moved') && problemas.push(m.text()));
    page.on('pageerror', (e) => problemas.push(e.message));
    page.on('request', (r) => new URL(r.url()).hostname !== '127.0.0.1' && problemas.push(`Sale a ${r.url()}`));
    await usar(page);
    expect(problemas).toEqual([]);
  },
});

async function abrir(page: Page, horasDeEdad = 5, motivo: string | null = null, ruta = './'): Promise<void> {
  const ahora = Date.now();
  await page.route('**/datos/bandeja.json', (r) => r.fulfill({json: bandeja(ahora, horasDeEdad)}));
  await page.route('**/datos/descartadas.json', (r) => r.fulfill({json: descartadas(ahora)}));
  await page.route('**/datos/intento.json', (r) => r.fulfill({json: {momento: new Date(ahora - 3_600_000).toISOString(), motivo}}));
  await page.route('**/datos/globo.json', (r) => r.fulfill({json: {'1-2-30': recorrido()}}));
  await page.goto(ruta);
  await expect(page.getByRole('heading', {level: 1})).toBeVisible();
}

const seccion = (page: Page, nombre: RegExp) => page.getByRole('region', {name: nombre});

test('separa por urgencia y explica cada alerta', async ({pagina}, info) => {
  await abrir(pagina);
  await expect(pagina.getByRole('heading', {level: 1})).toHaveText('De 1.729 acercamientos, 1 pide preparar una maniobra');
  await expect(pagina.getByText('Conviene vigilar 25 parejas.')).toBeVisible();
  await expect(seccion(pagina, /^Preparar una maniobra/).getByText('Depende de un tamaño supuesto')).toBeVisible();
  await expect(seccion(pagina, /^Preparar una maniobra/).locator('details')).toHaveCount(1);
  await expect(seccion(pagina, /^Vigilar/).locator('details')).toHaveCount(15);
  await expect(seccion(pagina, /^Aún no se puede saber/).locator('details')).toHaveCount(0);

  await seccion(pagina, /^Preparar una maniobra/).locator('summary').click();
  await expect(pagina.getByText('1 entre 4.300, pasa de 1 entre 10.000')).toBeVisible();
  await expect(pagina.getByRole('img', {name: /^Dibujo del cruce: 330\sm/})).toBeVisible();
  await expect(pagina.getByText('Acelerar 2 cm/s')).toBeVisible();
  await expect(pagina.getByText('Se cruzan otra vez esta semana')).toBeVisible();
  expect(await pagina.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
  await pagina.screenshot({path: `capturas/${info.project.name}.png`, fullPage: true});
});

test('la portada enseña el día entero y el cruce más urgente', async ({pagina}, info) => {
  await abrir(pagina);
  await expect(pagina.getByRole('img', {name: /^Un punto por cada acercamiento: 1 pide preparar una maniobra; 28 conviene vigilarlos; 36 aún no .*1\.663 se descartan/})).toBeVisible();
  const urgente = pagina.getByRole('figure').filter({hasText: 'El cruce más urgente'});
  await expect(urgente).toContainText('1 entre 4.300');
  const esfera = urgente.getByRole('img', {name: 'La Tierra, con el camino de PRUEBA-1 y el de OTRO 2 hasta donde se cruzan.'});
  await expect(esfera).toBeAttached();
  await esfera.scrollIntoViewIfNeeded();
  // Se mueve sola una vez y se para en el cruce.
  const dibujo = () => esfera.evaluate((e) => (e as HTMLCanvasElement).toDataURL());
  await expect.poll(async () => (await dibujo()) === (await pagina.waitForTimeout(300).then(dibujo)), {timeout: 15_000}).toBe(true);
  await pagina.evaluate(() => scrollTo(0, 0));
  await pagina.screenshot({path: `capturas/${info.project.name}-portada.png`});
  await urgente.getByRole('link', {name: 'Ver por qué'}).click();
  await expect(pagina.getByRole('heading', {name: /^Preparar una maniobra/})).toBeInViewport();
});

test('el globo se queda quieto si se pide menos movimiento', async ({pagina}) => {
  await pagina.emulateMedia({reducedMotion: 'reduce'});
  await abrir(pagina);
  const esfera = pagina.getByRole('img', {name: /^La Tierra, con el camino de PRUEBA-1/});
  await esfera.scrollIntoViewIfNeeded();
  const dibujo = () => esfera.evaluate((e) => (e as HTMLCanvasElement).toDataURL());
  const antes = await dibujo();
  await pagina.waitForTimeout(700);
  expect(await dibujo()).toBe(antes);
  await pagina.getByRole('button', {name: 'Ver cómo se acercan'}).click();
  await expect.poll(dibujo).not.toBe(antes);
});

test('sin el camino del cruce no se promete lo que no se ve', async ({pagina}) => {
  await abrir(pagina);
  await pagina.route('**/datos/globo.json', (r) => r.fulfill({json: {}}));
  await pagina.reload();
  const urgente = pagina.getByRole('figure').filter({hasText: 'El cruce más urgente'});
  await expect(urgente.getByRole('img', {name: 'La Tierra', exact: true})).toBeAttached();
  await expect(urgente.getByRole('link', {name: 'Ver por qué'})).toBeVisible();
  await expect(urgente.getByRole('link', {name: 'Globo completo'})).toHaveCount(0);
  await expect(urgente).not.toContainText('El anillo es');
  await expect(urgente.getByRole('button')).toHaveCount(0);

  const alta = seccion(pagina, /^Preparar una maniobra/);
  await alta.locator('summary').click();
  // El globo se pide al llegar a él.
  await alta.locator('.mas').evaluate((e) => e.scrollIntoView({block: 'end'}));
  await expect(alta.getByRole('link', {name: 'Ver el cruce en el globo'})).toHaveCount(0);
});

test('un día sin maniobras se ve tranquilo', async ({pagina}, info) => {
  const datos = bandeja(Date.now(), 5);
  await abrir(pagina);
  await pagina.route('**/datos/bandeja.json', (r) => r.fulfill({json: {...datos, alertas: datos.alertas.filter((a) => a.propuesta !== 'MANIOBRA')}}));
  await pagina.reload();
  await expect(pagina.getByRole('heading', {level: 1})).toContainText('ninguno pide preparar una maniobra');
  const vacia = seccion(pagina, /^Preparar una maniobra/);
  await expect(vacia).toContainText('Ninguna ahora mismo');
  expect((await vacia.boundingBox())!.height).toBeLessThan(info.project.name === 'movil' ? 170 : 110);
  await vacia.scrollIntoViewIfNeeded();
  await pagina.screenshot({path: `capturas/${info.project.name}-tranquila.png`});
});

test('la imagen para compartir está en su sitio', async ({pagina}) => {
  await abrir(pagina);
  const imagen = await pagina.locator('meta[property="og:image"]').getAttribute('content');
  const respuesta = await pagina.request.get(`./${imagen!.split('/').at(-1)}`);
  expect(respuesta.status()).toBe(200);
  const png = await respuesta.body();
  expect([png.readUInt32BE(16), png.readUInt32BE(20)]).toEqual([1200, 630]);
});

test.describe('accesibilidad', () => {
  // axe se mete en la página para analizarla, y la política de seguridad lo impediría.
  test.use({bypassCSP: true});

  for (const colorScheme of ['light', 'dark'] as const) {
    test(`sin fallos en modo ${colorScheme === 'light' ? 'claro' : 'oscuro'}`, async ({page}, info) => {
      await page.emulateMedia({colorScheme});
      await abrir(page);
      for (const tabla of await page.locator('.cifras-tabla summary').all()) await tabla.click();
      await seccion(page, /^Vigilar/).locator('summary').first().click();
      await expect(page.getByRole('heading', {name: 'Por qué vigilarla'})).toBeVisible();
      const evaluacion = seccion(page, /^¿Se puede predecir/);
      await evaluacion.getByRole('button', {name: 'Empezar'}).click();
      await evaluacion.getByRole('button', {name: 'No, la dejaría'}).click();
      const {violations} = await new AxeBuilder({page}).analyze();
      expect(violations.map((v) => `${v.id}: ${v.nodes.map((n) => `${n.html} ${n.failureSummary}`).join(' | ')}`)).toEqual([]);
      if (colorScheme === 'dark') await page.screenshot({path: `capturas/${info.project.name}-oscuro.png`, fullPage: true});
    });
  }
});

test('un enlace directo baja a su sección, y en el móvil se ven las cifras', async ({pagina}) => {
  await abrir(pagina, 5, null, './#acierta');
  await expect(pagina.getByRole('heading', {name: '¿Acierta?'})).toBeInViewport();
  await expect(pagina.getByRole('heading', {name: /^Encuentra 1\.723 de los 1\.723 cruces comparables/})).toBeVisible();
  await pagina.getByText('Las cifras, a uno y a tres días').click();
  const examen = seccion(pagina, /^Examen con fechas pasadas/);
  await examen.scrollIntoViewIfNeeded();
  expect(await examen.evaluate((e) => e.scrollWidth - e.clientWidth)).toBeLessThanOrEqual(0);
});

test('en un móvil ninguna cabecera se parte a mitad de palabra', async ({pagina}, info) => {
  await abrir(pagina);
  await seccion(pagina, /^Preparar una maniobra/).locator('summary').click();
  await pagina.getByText('Las cifras, a uno y a tres días').click();
  await pagina.getByText('Las mismas cifras, en una tabla').click();
  for (const ancho of info.project.name === 'movil' ? [360, 375] : [1280]) {
    await pagina.setViewportSize({width: ancho, height: 740});
    const {vistas, partidas} = await pagina.evaluate(() => {
      const rango = document.createRange();
      const vistas = [...document.querySelectorAll('th, td, dt')].filter((e) => e.getClientRects().length);
      const partidas: string[] = [];
      for (const celda of vistas) {
        const textos = document.createTreeWalker(celda, NodeFilter.SHOW_TEXT);
        for (let texto = textos.nextNode(); texto; texto = textos.nextNode()) {
          for (const palabra of (texto.nodeValue ?? '').matchAll(/\S+/g)) {
            rango.setStart(texto, palabra.index);
            rango.setEnd(texto, palabra.index + palabra[0].length);
            if (new Set([...rango.getClientRects()].map((r) => Math.round(r.top))).size > 1) partidas.push(palabra[0]);
          }
        }
      }
      return {vistas: vistas.length, partidas};
    });
    expect(partidas, `a ${ancho} px`).toEqual([]);
    expect(vistas).toBeGreaterThan(50);
    await expect(pagina.getByRole('table')).toHaveCount(4);
    for (const nombre of [/^Comparación con SOCRATES/, /^Examen con fechas pasadas/]) {
      expect(await seccion(pagina, nombre).evaluate((e) => e.scrollWidth - e.clientWidth), `${nombre} a ${ancho} px`).toBeLessThanOrEqual(0);
    }
    expect(await pagina.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
    await seccion(pagina, /^¿Acierta/).screenshot({path: `capturas/${info.project.name}-tablas-${ancho}.png`});
  }
});

test('lo demás se carga cuando se pide', async ({pagina}) => {
  await abrir(pagina);
  await seccion(pagina, /^Aún no se puede saber/).getByRole('button', {name: 'Verlas'}).click();
  await expect(seccion(pagina, /^Aún no se puede saber/).locator('details')).toHaveCount(30);
  await seccion(pagina, /^Descartadas/).getByRole('button', {name: 'Verlas'}).click();
  await expect(seccion(pagina, /^Descartadas/).locator('details')).toHaveCount(15);

  await pagina.getByLabel('Satélite', {exact: true}).selectOption('PRUEBA-2');
  await expect(seccion(pagina, /^Vigilar/).locator('details')).toHaveCount(6);
  await expect(seccion(pagina, /^Preparar una maniobra/)).toContainText('Ninguna ahora mismo');
});

test('recuerda en este navegador lo ya mirado', async ({pagina}) => {
  await abrir(pagina);
  const primera = seccion(pagina, /^Preparar una maniobra/);
  await primera.locator('summary').click();
  await primera.getByRole('button', {name: 'Ya la he mirado'}).click();
  await expect(pagina.getByText('Te quedan 25 por mirar, de 26.')).toBeVisible();
  // Otra visita con los mismos datos.
  await pagina.reload();
  await expect(pagina.getByText('Te quedan 25 por mirar, de 26.')).toBeVisible();
});

test('se puede decidir con casos reales y ver cómo acabaron', async ({pagina}) => {
  await abrir(pagina);
  const evaluacion = seccion(pagina, /^¿Se puede predecir/);
  await expect(evaluacion.getByText('No se demuestra.')).toHaveCount(2);
  await evaluacion.getByText('Las mismas cifras, en una tabla').click();
  await expect(evaluacion.getByRole('row')).toHaveCount(4);
  await evaluacion.getByRole('button', {name: 'Empezar'}).click();
  await expect(evaluacion.getByRole('heading', {name: 'Caso 1 de 24'})).toBeVisible();
  const antes = await evaluacion.locator('circle').count();
  for (let caso = 1; caso <= 24; caso++) {
    await evaluacion.getByRole('button', {name: 'Sí, la revisaría'}).click();
    // Al decidir aparecen los avisos que faltaban. Se espera a que se pinten.
    if (caso === 1) await expect.poll(() => evaluacion.locator('circle').count()).toBeGreaterThan(antes);
    await evaluacion.getByRole('button', {name: caso < 24 ? 'Siguiente caso' : 'Ver el resultado'}).click();
  }
  // La mitad acabó mal, y se ha dicho siempre que sí.
  await expect(evaluacion.getByText('Aciertas 12 de 24')).toBeVisible();
  await expect(evaluacion.getByRole('heading', {name: 'Has terminado'})).toBeFocused();
  expect(await pagina.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
});

test('enseña el cruce en el globo', async ({pagina}, info) => {
  test.slow();
  await abrir(pagina);
  await seccion(pagina, /^Preparar una maniobra/).locator('summary').click();
  await pagina.getByRole('link', {name: 'Ver el cruce en el globo'}).click();
  await expect(pagina.getByRole('heading', {level: 1})).toHaveText('PRUEBA-1 y OTRO 2');
  await expect(pagina.getByRole('status')).toHaveText('En el cruce, casi en el mismo sitio.');
  await pagina.waitForSelector('body[data-listo]', {timeout: 60_000});
  await pagina.screenshot({path: `capturas/${info.project.name}-globo.png`, fullPage: true});

  await pagina.getByLabel('Tiempo').press('Home');
  await expect(pagina.getByRole('status')).toHaveText(/^45 minutos antes del cruce, a [\d.]+ km uno del otro\.$/);
  expect(await pagina.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);

  await pagina.goto('./globo.html#ninguno');
  await expect(pagina.getByRole('status')).toContainText('ya no está en la bandeja');
});

test('avisa de los datos antiguos y retira los caducados', async ({pagina}) => {
  await abrir(pagina, 40, 'Respuesta 503');
  await expect(pagina.getByText('Son antiguos:')).toBeVisible();
  await expect(pagina.getByText('se quedó sin datos nuevos')).toBeVisible();
  await expect(seccion(pagina, /^Vigilar/)).toBeVisible();

  await abrir(pagina, 100);
  await expect(pagina.getByRole('heading', {level: 1})).toHaveText('Sin alertas recientes');
  await expect(seccion(pagina, /^Vigilar/)).toHaveCount(0);
  await expect(pagina.getByRole('heading', {name: '¿Acierta?'})).toBeVisible();
});
