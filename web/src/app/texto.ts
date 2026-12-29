import type {Alerta, Motivo} from './datos';

const HORA = 3_600_000;
const DIA = 24 * HORA;

const entero = new Intl.NumberFormat('es-ES', {maximumFractionDigits: 0, useGrouping: 'always'});
const decimal = new Intl.NumberFormat('es-ES', {maximumFractionDigits: 1, useGrouping: 'always'});
const dosCifras = new Intl.NumberFormat('es-ES', {maximumSignificantDigits: 2, useGrouping: 'always'});
const momento = new Intl.DateTimeFormat('es-ES', {
  weekday: 'short',
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
  timeZone: 'UTC',
});

export const cifra = (n: number) => entero.format(n);
export const conDecimal = (n: number) => decimal.format(n);
export const plural = (n: number, uno: string, varios: string) => `${cifra(n)} ${n === 1 ? uno : varios}`;

/** Una probabilidad como «1 entre 4.300», que se entiende mejor que «2,3e-4». */
export function unoEntre(probabilidad: number | null): string {
  if (probabilidad === null) return 'sin calcular';
  if (probabilidad < 1e-9) return 'menos de 1 entre 1.000 millones';
  const entre = 1 / probabilidad;
  if (entre < 9.95e5) return `1 entre ${dosCifras.format(entre)}`;
  const millones = dosCifras.format(entre / 1e6);
  return millones === '1' ? '1 entre un millón' : `1 entre ${millones} millones`;
}

export function distancia(km: number): string {
  const metros = Math.abs(km) * 1000;
  return metros < 995 ? `${dosCifras.format(metros)} m` : `${conDecimal(Math.abs(km))} km`;
}

/** Días y horas, u horas y minutos: con dos unidades basta. */
export function duracion(ms: number): string {
  const minutos = Math.max(0, Math.round(ms / 60_000));
  if (minutos < 60) return `${minutos} min`;
  const horas = Math.floor(minutos / 60);
  if (horas < 24) return minutos % 60 ? `${horas} h ${minutos % 60} min` : `${horas} h`;
  const dias = Math.floor(horas / 24);
  const texto = dias === 1 ? '1 día' : `${dias} días`;
  return horas % 24 ? `${texto} y ${horas % 24} h` : texto;
}

export const fecha = (iso: string) => `${momento.format(new Date(iso))} UTC`;

export type Frescura = 'al-dia' | 'vieja' | 'caducada';

/** Las alertas caducan: a los cuatro días, más de la mitad de la ventana ya ha pasado. */
export function frescura(pasada: string, ahora: number): Frescura {
  const edad = ahora - Date.parse(pasada);
  if (edad > 4 * DIA) return 'caducada';
  return edad > 36 * HORA ? 'vieja' : 'al-dia';
}

export type Grupo = 'maniobra' | 'vigilar' | 'sinDatos' | 'descartar';

/**
 * El método propone vigilar tanto lo que preocupa como lo que aún no se puede saber. La web lo separa para que lo segundo no tape lo primero.
 */
export function grupoDe(alerta: Alerta): Grupo {
  if (alerta.propuesta === 'MANIOBRA') return 'maniobra';
  if (alerta.propuesta === 'DESCARTAR') return 'descartar';
  const m = alerta.motivos;
  return m.includes('DATOS_IMPRECISOS') && !m.includes('PROBABILIDAD_MEDIA') && !m.includes('PEOR_CASO_ALTO') ? 'sinDatos' : 'vigilar';
}

/** Los mismos dos objetos se cruzan a menudo en varias vueltas seguidas: se cuentan juntos y manda el cruce más probable. */
export interface Pareja {
  clave: string;
  peor: Alerta;
  resto: Alerta[];
}

const peso = (a: Alerta) => a.probabilidad ?? -1;

export function parejas(alertas: readonly Alerta[]): Pareja[] {
  const juntas = new Map<string, Alerta[]>();
  for (const a of alertas) {
    const clave = `${a.principal.norad}-${a.otro.norad}`;
    const grupo = juntas.get(clave);
    if (grupo) grupo.push(a);
    else juntas.set(clave, [a]);
  }
  return [...juntas]
    .map(([clave, cruces]) => {
      const peor = cruces.reduce((x, y) => (peso(y) > peso(x) ? y : x));
      const resto = cruces.filter((c) => c !== peor).sort((x, y) => Date.parse(x.tca) - Date.parse(y.tca));
      return {clave, peor, resto};
    })
    .sort((x, y) => peso(y.peor) - peso(x.peor) || Date.parse(x.peor.tca) - Date.parse(y.peor.tca));
}

export function explicar(motivo: Motivo, a: Alerta): string {
  switch (motivo) {
    case 'PROBABILIDAD_ALTA':
      return `La probabilidad estimada, ${unoEntre(a.probabilidad)}, pasa de 1 entre 10.000. A partir de ahí maniobran muchas misiones en órbita baja.`;
    case 'PROBABILIDAD_MEDIA':
      return `La probabilidad estimada, ${unoEntre(a.probabilidad)}, no llega al nivel de maniobra (1 entre 10.000), pero pasa de 1 entre un millón.`;
    case 'PROBABILIDAD_BAJA':
      return `La probabilidad estimada es baja: ${unoEntre(a.probabilidad)}.`;
    case 'PEOR_CASO_ALTO':
      return `Si el error de los datos no fuera el que suponemos, la probabilidad podría subir hasta ${unoEntre(a.peorCaso)}.`;
    case 'DATOS_IMPRECISOS':
      return 'Los datos son tan imprecisos que una probabilidad baja no tranquiliza: con otros mejores podría subir.';
    case 'SEPARADOS_EN_ALTURA':
      return `Pasan a distinta altura: los separan ${distancia(a.plano.y)}, más de tres veces el error que suponemos.`;
    case 'CRUCE_LENTO':
      return 'Se cruzan muy despacio, y el cálculo habitual de la probabilidad no sirve para eso.';
  }
}

const TIPOS = {SATELITE: 'satélite', COHETE: 'resto de cohete', RESTO: 'basura espacial', DESCONOCIDO: 'objeto sin identificar'};
export const tipo = (a: Alerta) => TIPOS[a.otro.tipo];

const PROPUESTAS = {MANIOBRA: 'preparar una maniobra', VIGILAR: 'vigilar', DESCARTAR: 'descartar'};

export function cambio(a: Alerta): string {
  if (!a.desde || !a.antes) return 'Es nueva: no salía en la pasada anterior.';
  return `Se sigue desde el ${fecha(a.desde)}. La vez anterior se preveían ${distancia(a.antes.distanciaKm)} y se proponía ${PROPUESTAS[a.antes.propuesta]}.`;
}
