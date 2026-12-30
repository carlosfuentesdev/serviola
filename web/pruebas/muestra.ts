import type {Alerta, Bandeja, Motivo, Propuesta} from '../src/app/datos';

const HORA = 3_600_000;

interface Resumen {
  horas: number;
  otro: number;
  propuesta: Propuesta;
  motivos: Motivo[];
  probabilidad: number | null;
  principal?: number;
}

/** Satélites inventados: la muestra no se confunde con una alerta de verdad. */
export function alerta(ahora: number, r: Resumen): Alerta {
  const principal = r.principal ?? 1;
  return {
    id: `${principal}-${r.otro}-${r.horas}`,
    principal: {norad: 90_000 + principal, nombre: `PRUEBA-${principal}`, tipo: 'SATELITE', edadDatosDias: 1.4, radioM: 0.45, tamano: 'CATALOGO'},
    otro: {norad: 95_000 + r.otro, nombre: `RESTO-${r.otro} DE UN COHETE INVENTADO`, tipo: 'RESTO', edadDatosDias: 2.1, radioM: 0.15, tamano: 'SUPUESTO'},
    tca: new Date(ahora + r.horas * HORA).toISOString(),
    distanciaKm: 0.66,
    alturaKm: 0.33,
    velocidadKms: 13.8,
    radioM: 0.6,
    probabilidad: r.probabilidad,
    peorCaso: r.probabilidad === null ? null : Math.min(1, r.probabilidad * 40),
    cerca: r.probabilidad === null ? null : 0.213,
    propuesta: r.propuesta,
    motivos: r.motivos,
    plano: {x: 0.57, y: 0.33, cxx: 1.2, cxy: 0.004, cyy: 0.012},
    desde: r.otro % 2 ? null : new Date(ahora - 20 * HORA).toISOString(),
    antes: r.otro % 2 ? null : {distanciaKm: 1.7, propuesta: 'VIGILAR'},
  };
}

export function descartadas(ahora: number): Alerta[] {
  return Array.from({length: 40}, (_, i) =>
    alerta(ahora, {horas: 2 + i, otro: 500 + i, propuesta: 'DESCARTAR', motivos: ['PROBABILIDAD_BAJA', 'SEPARADOS_EN_ALTURA'], probabilidad: 1e-12}),
  );
}

export function bandeja(ahora: number, horasDeEdad: number): Bandeja {
  const alertas = [
    alerta(ahora, {horas: 30, otro: 2, propuesta: 'MANIOBRA', motivos: ['PROBABILIDAD_ALTA'], probabilidad: 2.3e-4}),
    ...[50, 51.6, 53.2].map((horas) =>
      alerta(ahora, {horas, otro: 3, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_MEDIA', 'PEOR_CASO_ALTO'], probabilidad: 2e-5 / horas}),
    ),
    ...Array.from({length: 24}, (_, i) =>
      alerta(ahora, {
        horas: 5 + i * 5,
        otro: 10 + i,
        principal: 1 + (i % 4),
        propuesta: 'VIGILAR',
        motivos: ['PROBABILIDAD_MEDIA', 'SEPARADOS_EN_ALTURA'],
        probabilidad: 9e-6 / (i + 1),
      }),
    ),
    // Se cruza otra vez con el de la maniobra: cuenta con ella, no aparte.
    alerta(ahora, {horas: 31.6, otro: 2, propuesta: 'VIGILAR', motivos: ['PROBABILIDAD_MEDIA'], probabilidad: 8e-6}),
    alerta(ahora, {horas: 70, otro: 60, propuesta: 'VIGILAR', motivos: ['CRUCE_LENTO'], probabilidad: null}),
    ...Array.from({length: 35}, (_, i) =>
      alerta(ahora, {
        horas: 110 + i,
        otro: 100 + i,
        propuesta: 'VIGILAR',
        motivos: ['PROBABILIDAD_BAJA', 'DATOS_IMPRECISOS'],
        probabilidad: 3e-8 * (i + 1),
      }),
    ),
    // Ya ha pasado: no debe salir.
    alerta(ahora, {horas: -1, otro: 999, propuesta: 'MANIOBRA', motivos: ['PROBABILIDAD_ALTA'], probabilidad: 1e-3}),
  ];
  const tramo = (horas: number, n: number, deSocrates = n * 6) => ({
    horas,
    deSocrates,
    deSocratesComparables: n,
    encontrados: n,
    propios: n * 6 + 3,
    propiosComparables: n,
    deMas: 0,
    distanciaMedianaM: 1.2,
    distanciaMaximaM: 9.4,
  });
  return {
    pasada: new Date(ahora - horasDeEdad * HORA).toISOString(),
    metodo: 'umbrales-3',
    codigo: 'local',
    cribado: {objetos: 29_545, vigilados: 59, parejas: 249_732, acercamientos: 1_729, segundos: 45.85},
    examen: {desde: new Date(ahora - 9 * HORA).toISOString(), objetos: 24_613, objetosIguales: 5_812, tramos: [tramo(24, 40), tramo(72, 130), tramo(168, 1_723, 1_759)]},
    propuestas: {MANIOBRA: 2, VIGILAR: 64, DESCARTAR: 1_663},
    maniobras: [
      {
        alerta: '1-2-30',
        plan: {
          impulso: {momento: new Date(ahora + 26 * HORA).toISOString(), metrosPorSegundo: 0.02},
          vueltasAntes: 2.5,
          probabilidad: 4e-7,
          distanciaKm: 1.9,
          cambioAlturaKm: 0.036,
          parejas: 9_814,
          descartadas: 1,
        },
      },
    ],
    registro: {pasadas: 5, primera: new Date(ahora - 60 * HORA).toISOString(), predicciones: 8_640},
    aciertos: [{horas: 24, cerradas: 210, anunciadas: 188, errorMedianoKm: 0.62, cercanas: 9, cercanasAvisadas: 7, cercanasDescartadas: 1}],
    alertas,
  };
}

/** Dos órbitas circulares que se cruzan sobre el ecuador. */
export function recorrido() {
  const camino = (inclinacion: number) =>
    Array.from({length: 31}, (_, i) => {
      const angulo = ((i - 15) * 180 * 2 * Math.PI) / 5700;
      return [Math.cos(angulo), Math.sin(angulo) * Math.cos(inclinacion), Math.sin(angulo) * Math.sin(inclinacion)].map((x) => Math.round(6900 * x));
    }).flat();
  return {tca: new Date().toISOString(), pasoSegundos: 180, nombres: ['PRUEBA-1', 'OTRO 2'], km: [camino(1.7), camino(0.9)]};
}
