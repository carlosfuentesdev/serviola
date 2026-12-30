import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import {dibujar, redondo, rejilla} from '../src/app/geometria.ts';
import {describirPlan, describirTamano, distancia, duracion, enCien, explicar, fecha, fechaLarga, frescura, grupoDe, parejas, puntos, titular, unoEntre} from '../src/app/texto.ts';
import {tierraFirme} from '../src/app/tierra.ts';
import {posicion} from '../globo/interpolar.ts';
import {alerta, recorrido} from './muestra.ts';

const AHORA = Date.UTC(2026, 11, 30, 12);

test('una probabilidad se lee como «1 entre N»', () => {
  assert.equal(unoEntre(2.3e-4), '1 entre 4.300');
  assert.equal(unoEntre(1e-4), '1 entre 10.000');
  assert.equal(unoEntre(1e-6), '1 entre un millón');
  assert.equal(unoEntre(4e-8), '1 entre 25 millones');
  assert.equal(unoEntre(2e-24), 'menos de 1 entre 1.000 millones');
  assert.equal(unoEntre(0), 'menos de 1 entre 1.000 millones');
  assert.equal(unoEntre(null), 'sin calcular');
});

test('la probabilidad de pasar cerca se lee en tanto por ciento', () => {
  assert.equal(enCien(0.213).replace(/\s/, ' '), '21,3 %');
  assert.equal(enCien(4e-5), 'menos del 0,1 %');
  assert.equal(enCien(null), 'sin calcular');
});

test('la distancia pasa de metros a kilómetros sin saltos raros', () => {
  assert.equal(distancia(0.384), '380\u00a0m');
  assert.equal(distancia(-0.33), '330\u00a0m');
  assert.equal(distancia(0.999), '1\u00a0km');
  assert.equal(distancia(4.63976), '4,6\u00a0km');
});

test('el titular sirve con ninguna, una o varias', () => {
  assert.equal(titular(1_729, 2), 'De 1.729 acercamientos, 2\u00a0piden preparar una maniobra');
  assert.equal(titular(1_729, 1), 'De 1.729 acercamientos, 1\u00a0pide preparar una maniobra');
  assert.equal(titular(1_729, 0), 'De 1.729 acercamientos, ninguno pide preparar una maniobra');
});

test('cada tamaño dice de dónde sale', () => {
  const a = alerta(AHORA, {horas: 1, otro: 1, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_MEDIA'], probabilidad: 1e-5});
  assert.equal(describirTamano(a), 'Radio del satélite: 0,45 m, según el catálogo. Del otro objeto: 0,15 m, supuesto, porque no hay dato.');
});

test('la cuenta atrás usa dos unidades', () => {
  assert.equal(duracion(45 * 60_000), '45\u00a0min');
  assert.equal(duracion(3 * 3_600_000), '3\u00a0h');
  assert.equal(duracion(142 * 60_000), '2\u00a0h\u00a022\u00a0min');
  assert.equal(duracion(26 * 3_600_000), '1\u00a0día y 2\u00a0h');
  assert.equal(duracion(48 * 3_600_000), '2\u00a0días');
  assert.equal(duracion(-5), '0\u00a0min');
});

test('en una frase, la fecha lleva el día entero', () => {
  assert.equal(fechaLarga('2026-12-29T23:20:00Z'), 'martes 29 de diciembre a las 23:20\u00a0UTC');
  assert.match(fecha('2026-12-29T23:20:00Z'), /^mar, 29 dic, 23:20\sUTC$/);
});

test('los datos envejecen a las 36 horas y caducan a los cuatro días', () => {
  const hace = (horas: number) => frescura(new Date(AHORA - horas * 3_600_000).toISOString(), AHORA);
  assert.deepEqual([hace(35), hace(37), hace(95), hace(97)], ['al-dia', 'vieja', 'vieja', 'caducada']);
});

test('lo que aún no se puede saber no se mezcla con lo que hay que vigilar', () => {
  const grupo = (motivos: Parameters<typeof alerta>[1]['motivos'], probabilidad: number | null) =>
    grupoDe(alerta(AHORA, {horas: 9, otro: 1, propuesta: 'VIGILAR', motivos, probabilidad}));
  assert.equal(grupo(['PROBABILIDAD_BAJA', 'DATOS_IMPRECISOS'], 1e-8), 'sinDatos');
  assert.equal(grupo(['PROBABILIDAD_BAJA', 'PEOR_CASO_ALTO', 'DATOS_IMPRECISOS'], 9e-7), 'vigilar');
  assert.equal(grupo(['PROBABILIDAD_MEDIA', 'DATOS_IMPRECISOS'], 1e-5), 'vigilar');
  assert.equal(grupo(['CRUCE_LENTO'], null), 'sinDatos');
});

test('los cruces de la misma pareja se juntan y manda el más urgente', () => {
  const cruce = (horas: number, otro: number, probabilidad: number | null) =>
    alerta(AHORA, {horas, otro, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_MEDIA'], probabilidad});
  const juntas = parejas([cruce(8, 1, 1e-6), cruce(4, 2, null), cruce(6, 1, 5e-6), cruce(3, 1, 2e-6)]);
  assert.deepEqual(juntas.map((p) => [p.clave, p.peor.id, p.resto.map((r) => r.id)]), [
    ['90001-95001', '1-1-6', ['1-1-3', '1-1-8']],
    ['90001-95002', '1-2-4', []],
  ]);
});

test('una pareja va donde es más urgente, aunque otro cruce sea más probable', () => {
  const vigilar = alerta(AHORA, {horas: 5, otro: 1, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_BAJA', 'PEOR_CASO_ALTO'], probabilidad: 1e-9});
  const sinDatos = alerta(AHORA, {horas: 9, otro: 1, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_BAJA', 'DATOS_IMPRECISOS'], probabilidad: 9e-7});
  assert.deepEqual(parejas([sinDatos, vigilar]).map((p) => p.peor.id), [vigilar.id]);
});

test('la maniobra se cuenta con el verbo que toca', () => {
  const plan = {
    impulso: {momento: new Date(AHORA).toISOString(), metrosPorSegundo: -0.05},
    vueltasAntes: 0.5,
    probabilidad: 0,
    distanciaKm: null,
    cambioAlturaKm: -0.09,
    parejas: 9_814,
    descartadas: 0,
  };
  const frases = describirPlan({alerta: 'x', plan}).join(' ');
  assert.match(frases, /^Frenar 5 cm\/s .* 0,5 vueltas .* bajaría 90\sm .* Ya no pasarían a menos de 5 km\. .* 9\.814 parejas/);
  assert.match(describirPlan({alerta: 'x', plan: null}).join(' '), /^Ninguno/);
});

test('entre dos posiciones del globo no se pierde el camino', () => {
  const {km, pasoSegundos} = recorrido();
  const real = (s: number) => 6900 * Math.cos((s * 2 * Math.PI) / 5700);
  for (const s of [-2700, -2650, -1000, -90, 0, 90, 1234, 2650, 2700]) {
    assert.ok(Math.abs(posicion(km[0]!, pasoSegundos, s)[0] - real(s)) < 3, `a los ${s} s`);
  }
  assert.deepEqual(posicion(km[0]!, pasoSegundos, 0), [6900, 0, 0]);
});

test('cada motivo se explica con sus cifras', () => {
  const a = alerta(AHORA, {horas: 9, otro: 1, propuesta: 'MANIOBRA', motivos: ['PROBABILIDAD_ALTA'], probabilidad: 2.3e-4});
  assert.match(explicar('PROBABILIDAD_ALTA', a), /1 entre 4\.300/);
  assert.match(explicar('PEOR_CASO_ALTO', a), /1 entre 110/);
  assert.match(explicar('SEPARADOS_EN_ALTURA', a), /330\sm/);
});

test('el dibujo conserva la proporción y cabe entero', () => {
  const plano = {x: 0.57, y: 0.33, cxx: 1.2, cxy: 0.004, cyy: 0.012};
  const d = dibujar(plano, 320, 200);
  assert.ok(Math.abs((d.x - 160) / (100 - d.y) - plano.x / plano.y) < 1e-9);
  assert.ok(d.x + d.largo <= 320 && d.x - d.largo >= 0);
  assert.ok(d.largo > 9 * d.corto);
  assert.deepEqual([redondo(0.7), redondo(23), redondo(4.9)], [0.5, 20, 2]);
});

test('las cifras del examen con fechas pasadas son las del informe publicado', () => {
  const r = JSON.parse(readFileSync(new URL('../../docs/hoy/resultado.json', import.meta.url), 'utf8'));
  const texto = readFileSync(new URL('../src/app/acierta.ts', import.meta.url), 'utf8');
  assert.ok(texto.includes(`${r.mide.toLocaleString('es-ES')} cruces`));
  for (const modelo of ['distancia', 'fisico', 'probabilidad']) {
    const cifras = ['1', '3'].map((dias) => {
      const m = r.antelaciones[dias].modelos.find((x: {modelo: string}) => x.modelo === modelo);
      return `<td>${(100 * m.precision_media).toFixed(1).replace('.', ',')} %</td>`;
    });
    assert.match(texto, new RegExp(cifras.join('\\s*')));
  }
  // Y las de la gráfica, que son las mejoras a un día.
  for (const modelo of ['fisico', 'aprendido', 'probabilidad']) {
    const m = r.antelaciones['1'].modelos.find((x: {modelo: string}) => x.modelo === modelo);
    const [valor, desde, hasta] = [m.mejora, ...m.mejora_ic].map((x: number) => Number(x.toFixed(3)));
    assert.ok(texto.includes(`valor: ${valor}, ic: [${desde}, ${hasta}]`), modelo);
  }
});

test('una diferencia lleva siempre su signo', () => {
  assert.equal(puntos(0.0276), '+2,8');
  assert.equal(puntos(-0.109), '-10,9');
  assert.equal(puntos(0), '0');
});

test('la cuadrícula de la portada coloca todos los puntos, sean pocos o muchos', () => {
  for (const [total, ancho] of [[0, 300], [1, 300], [1_724, 320], [1_724, 640], [9_000, 640]] as const) {
    const {celda, columnas, alto} = rejilla(total, ancho, 190);
    assert.ok(Math.abs(celda * columnas - ancho) < 1e-9);
    assert.ok(Math.ceil(total / columnas) * celda <= alto);
    assert.ok(celda <= 14);
  }
});

test('el mapa de puntos pone la tierra donde está', () => {
  const puntosDeTierra = tierraFirme();
  const hay = (latitud: number, longitud: number) => {
    const [a, b] = [(latitud * Math.PI) / 180, (longitud * Math.PI) / 180];
    const [x, y, z] = [Math.cos(a) * Math.cos(b), Math.cos(a) * Math.sin(b), Math.sin(a)];
    for (let i = 0; i < puntosDeTierra.length; i += 3) {
      // A menos de dos grados.
      if (puntosDeTierra[i]! * x + puntosDeTierra[i + 1]! * y + puntosDeTierra[i + 2]! * z > Math.cos((2 * Math.PI) / 180)) return true;
    }
    return false;
  };
  assert.ok(hay(40, -4), 'Madrid');
  assert.ok(hay(-25, 135), 'Australia');
  assert.ok(!hay(0, -140), 'Pacífico');
  assert.ok(!hay(35, -40), 'Atlántico');
});
