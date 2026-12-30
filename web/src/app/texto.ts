import type {Alerta, Maniobra, Motivo, Objeto} from './datos';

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

const dia = new Intl.DateTimeFormat('es-ES', {weekday: 'long', day: 'numeric', month: 'long', timeZone: 'UTC'});
const hora = new Intl.DateTimeFormat('es-ES', {hour: '2-digit', minute: '2-digit', timeZone: 'UTC'});

export const cifra = (n: number) => entero.format(n);
export const conDecimal = (n: number) => decimal.format(n);
const enPorcentaje = new Intl.NumberFormat('es-ES', {style: 'percent', maximumFractionDigits: 1});
export const porcentaje = (parte: number) => enPorcentaje.format(parte);
const enPuntos = new Intl.NumberFormat('es-ES', {maximumFractionDigits: 1, signDisplay: 'exceptZero'});
/** Una diferencia entre dos porcentajes, en puntos y con su signo. */
export const puntos = (diferencia: number) => enPuntos.format(100 * diferencia);
export const plural = (n: number, uno: string, varios: string) => `${cifra(n)} ${n === 1 ? uno : varios}`;

/** Una probabilidad de las que se entienden en tanto por ciento. */
export function enCien(probabilidad: number | null | undefined): string {
  if (probabilidad == null) return 'sin calcular';
  return probabilidad < 0.001 ? 'menos del 0,1 %' : porcentaje(probabilidad);
}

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
  return metros < 995 ? `${dosCifras.format(metros)}\u00a0m` : `${conDecimal(Math.abs(km))}\u00a0km`;
}

/** Días y horas, u horas y minutos: con dos unidades basta. */
export function duracion(ms: number): string {
  const minutos = Math.max(0, Math.round(ms / 60_000));
  if (minutos < 60) return `${minutos}\u00a0min`;
  const horas = Math.floor(minutos / 60);
  if (horas < 24) return minutos % 60 ? `${horas}\u00a0h\u00a0${minutos % 60}\u00a0min` : `${horas}\u00a0h`;
  const dias = Math.floor(horas / 24);
  const texto = dias === 1 ? '1\u00a0día' : `${dias}\u00a0días`;
  return horas % 24 ? `${texto} y ${horas % 24}\u00a0h` : texto;
}

/** Para cifras y tablas. En medio de una frase, «mar, 29 dic» se lee mal: ahí va `fechaLarga`. */
export const fecha = (iso: string) => `${momento.format(new Date(iso))}\u00a0UTC`;
export const fechaLarga = (iso: string) => `${dia.format(new Date(iso)).replace(',', '')} a las ${hora.format(new Date(iso))}\u00a0UTC`;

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
  if (m.includes('CRUCE_LENTO')) return 'sinDatos';
  return m.includes('DATOS_IMPRECISOS') && !m.includes('PROBABILIDAD_MEDIA') && !m.includes('PEOR_CASO_ALTO') ? 'sinDatos' : 'vigilar';
}

/** Los mismos dos objetos se cruzan a menudo en varias vueltas seguidas: se cuentan juntos y manda el cruce más urgente. */
export interface Pareja {
  clave: string;
  peor: Alerta;
  resto: Alerta[];
}

const URGENCIA: Record<Grupo, number> = {maniobra: 3, vigilar: 2, sinDatos: 1, descartar: 0};

/** Primero la urgencia y después la probabilidad. Los cruces lentos, que no la tienen, van al final de su grupo. */
const peso = (a: Alerta) => URGENCIA[grupoDe(a)] * 2 + (a.probabilidad ?? -0.5);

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
      return 'Se cruzan muy despacio, y el cálculo habitual de la probabilidad no sirve para eso. Se sabe que pasarán cerca, pero no cuánto riesgo hay.';
  }
}

/** Con números, para que se vea de un vistazo cuánto se ha quitado de en medio. */
export function titular(acercamientos: number, maniobras: number): string {
  const total = `De ${plural(acercamientos, 'acercamiento', 'acercamientos')}`;
  if (!acercamientos) return 'Ningún acercamiento a la vista';
  if (!maniobras) return `${total}, ninguno pide preparar una maniobra`;
  return `${total}, ${maniobras === 1 ? '1\u00a0pide' : `${cifra(maniobras)}\u00a0piden`} preparar una maniobra`;
}

const ORIGENES = {
  CATALOGO: 'según el catálogo',
  ESTIMADO: 'estimado',
  RADAR: 'calculado por su reflejo en el radar',
  SUPUESTO: 'supuesto, porque no hay dato',
};
const origen = (o: Objeto) => `${dosCifras.format(o.radioM)} m, ${ORIGENES[o.tamano]}`;
export const describirTamano = (a: Alerta) => `Radio del satélite: ${origen(a.principal)}. Del otro objeto: ${origen(a.otro)}.`;

/** Sin saber el tamaño, la probabilidad puede variar mucho: va con el cuadrado del radio. */
export const tamanoSupuesto = (a: Alerta) => a.principal.tamano === 'SUPUESTO' || a.otro.tamano === 'SUPUESTO';

const TIPOS = {SATELITE: 'satélite', COHETE: 'resto de cohete', RESTO: 'basura espacial', DESCONOCIDO: 'objeto sin identificar'};
export const tipo = (a: Alerta) => TIPOS[a.otro.tipo];

const PROPUESTAS = {MANIOBRA: 'preparar una maniobra', VIGILAR: 'vigilar', DESCARTAR: 'descartar'};

export function cambio(a: Alerta, hayAnterior: boolean): string {
  if (!hayAnterior) return 'Es la primera pasada: todavía no hay con qué comparar.';
  if (!a.desde || !a.antes) return 'Es nueva: no salía en la pasada anterior.';
  return `Se sigue desde el ${fechaLarga(a.desde)}. La vez anterior se preveían ${distancia(a.antes.distanciaKm)} y se proponía ${PROPUESTAS[a.antes.propuesta]}.`;
}

export function describirPlan(m: Maniobra): string[] {
  const p = m.plan;
  if (!p) {
    return ['Ninguno de los impulsos probados la evita sin crear otra alerta, o ya no da tiempo. Se prueban de hasta 50 cm/s y se dejan tres horas para prepararlos.'];
  }
  const {momento: cuando, metrosPorSegundo} = p.impulso;
  const verbo = metrosPorSegundo > 0 ? 'Acelerar' : 'Frenar';
  const sentido = p.cambioAlturaKm > 0 ? 'subiría' : 'bajaría';
  const despues = p.distanciaKm === null ? 'Ya no pasarían a menos de 5 km' : `Pasarían a ${distancia(p.distanciaKm)}, con una probabilidad de ${unoEntre(p.probabilidad)}`;
  const otras = p.descartadas
    ? ` Se ha${p.descartadas === 1 ? '' : 'n'} descartado ${plural(p.descartadas, 'opción más pequeña que la creaba', 'opciones más pequeñas que la creaban')}.`
    : '';
  return [
    `${verbo} ${conDecimal(Math.abs(metrosPorSegundo) * 100)} cm/s el ${fechaLarga(cuando)}, ${conDecimal(p.vueltasAntes)} vueltas a la Tierra antes del cruce. La órbita ${sentido} ${distancia(p.cambioAlturaKm)} de media.`,
    `${despues}. Con la órbita nueva se han vuelto a revisar ${cifra(p.parejas)} parejas y no aparece otra alerta de maniobra.${otras}`,
  ];
}
