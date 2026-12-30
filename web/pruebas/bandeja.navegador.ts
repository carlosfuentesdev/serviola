import {AxeBuilder} from '@axe-core/playwright';
import {expect, type Page, test as base} from '@playwright/test';
import {bandeja, descartadas, recorrido} from './muestra.ts';

/** Cada prueba falla también si algo rompe la política de seguridad, escribe un error o sale de este servidor. */
const test = base.extend<{pagina: Page}>({
  pagina: async ({page}, usar) => {
    const problemas: string[] = [];
    page.on('console', (m) => m.type() === 'error' && problemas.push(m.text()));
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
  await expect(pagina.getByRole('img', {name: /^Dibujo del cruce: 330 m/})).toBeVisible();
  await expect(pagina.getByText('Acelerar 2 cm/s')).toBeVisible();
  await expect(pagina.getByText('Se cruzan otra vez esta semana')).toBeVisible();
  expect(await pagina.evaluate(() => document.documentElement.scrollWidth - innerWidth)).toBeLessThanOrEqual(0);
  await pagina.screenshot({path: `capturas/${info.project.name}.png`, fullPage: true});
});

test.describe('accesibilidad', () => {
  // axe se mete en la página para analizarla, y la política de seguridad lo impediría.
  test.use({bypassCSP: true});

  for (const colorScheme of ['light', 'dark'] as const) {
    test(`sin fallos en modo ${colorScheme === 'light' ? 'claro' : 'oscuro'}`, async ({page}, info) => {
      await page.emulateMedia({colorScheme});
      await abrir(page);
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
  const examen = seccion(pagina, /^Examen con fechas pasadas/);
  await examen.scrollIntoViewIfNeeded();
  expect(await examen.evaluate((e) => e.scrollWidth - e.clientWidth)).toBeLessThanOrEqual(0);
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
  await pagina.route('**/datos/globo.json', (r) => r.fulfill({json: {'1-2-30': recorrido()}}));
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
