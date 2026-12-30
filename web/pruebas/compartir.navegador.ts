import {expect, test} from '@playwright/test';
import {readFileSync} from 'node:fs';
import {posicion, type Recorrido} from '../globo/interpolar.ts';
import {tierraFirme} from '../src/app/tierra.ts';

type Vector = [number, number, number];

/** Dibuja la imagen para compartir, `public/compartir.png`, a partir de un cruce real del 29 de diciembre de 2026. Para cambiarla, se copia de las capturas. */
test('dibuja la imagen para compartir', async ({page}, info) => {
  test.skip(info.project.name !== 'escritorio');
  const cruce = JSON.parse(readFileSync(new URL('../compartir/cruce.json', import.meta.url), 'utf8')) as Recorrido;
  const letra = readFileSync(
    new URL('../node_modules/@fontsource-variable/atkinson-hyperlegible-next/files/atkinson-hyperlegible-next-latin-wght-normal.woff2', import.meta.url),
  ).toString('base64');

  const [cx, cy, radio] = [905, 330, 265];
  const [x0, y0, z0] = posicion(cruce.km[0], cruce.pasoSegundos, 0);
  const latitud = Math.atan2(z0, Math.hypot(x0, y0)) * 0.75;
  const longitud = Math.atan2(y0, x0) + 0.45;
  const [sa, ca, so, co] = [Math.sin(latitud), Math.cos(latitud), Math.sin(longitud), Math.cos(longitud)];
  const proyectar = ([x, y, z]: Vector): Vector => {
    const k = radio / 6371;
    return [cx + k * (-x * so + y * co), cy - k * (-x * sa * co - y * sa * so + z * ca), k * (x * ca * co + y * ca * so + z * sa)];
  };
  const tierra = tierraFirme();
  let puntos = '';
  for (let i = 0; i < tierra.length; i += 3) {
    const [x, y, z] = proyectar([tierra[i]! * 6371, tierra[i + 1]! * 6371, tierra[i + 2]! * 6371]);
    if (z > 0) puntos += `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${(1.7 + (1.7 * z) / radio).toFixed(1)}" opacity="${(0.25 + (0.75 * z) / radio).toFixed(2)}"/>`;
  }
  const camino = (km: number[]) => {
    let d = '';
    let suelto = true;
    for (let t = -45 * 60; t <= 45 * 60; t += 45) {
      const [x, y, z] = proyectar(posicion(km, cruce.pasoSegundos, t));
      const tapado = z < 0 && Math.hypot(x - cx, y - cy) < radio;
      if (!tapado) d += `${suelto ? 'M' : 'L'}${x.toFixed(1)} ${y.toFixed(1)}`;
      suelto = tapado;
    }
    return d;
  };
  const [ax, ay] = proyectar([x0, y0, z0]);
  await page.setViewportSize({width: 1200, height: 630});
  await page.setContent(`<style>
      @font-face { font-family: L; src: url(data:font/woff2;base64,${letra}); font-weight: 200 800 }
      body { margin: 0 } text { font-family: L; fill: #e3ebea }
    </style>
    <svg xmlns="http://www.w3.org/2000/svg" width="1200" height="630">
      <rect width="1200" height="630" fill="#08131a"/>
      <circle cx="${cx}" cy="${cy}" r="${radio}" fill="#11262f" stroke="#3c6570" stroke-width="1.5"/>
      <g fill="#5f929b">${puntos}</g>
      <g fill="none" stroke-width="3.5"><path d="${camino(cruce.km[1])}" stroke="#f2f6f5"/><path d="${camino(cruce.km[0])}" stroke="#ff9466"/></g>
      <circle cx="${ax}" cy="${ay}" r="6" fill="#f2f6f5"/><circle cx="${ax}" cy="${ay}" r="16" fill="none" stroke="#ff9466" stroke-width="5"/>
      <path d="M72 96l17 17-17 17-17-17z" fill="#ff9466"/>
      <text x="104" y="127" font-size="42" font-weight="750">Serviola</text>
      <text font-size="62" font-weight="750" letter-spacing="-1"><tspan x="56" y="262">Qué alertas</tspan><tspan x="56" y="332">de choque de</tspan><tspan x="56" y="402">satélites mirar</tspan><tspan x="56" y="472">primero</tspan></text>
      <text x="56" y="552" font-size="28" style="fill:#a3b7bf">Y por qué, con datos públicos</text>
    </svg>`);
  await page.evaluate(() => document.fonts.ready);
  const png = await page.screenshot({path: 'capturas/compartir.png'});
  expect(png.length).toBeGreaterThan(20_000);
});
