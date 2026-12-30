import type {Recorrido} from '../../globo/interpolar';

/** Lo que publica cada pasada. Lo escribe `Pasos.publicar`, en el módulo `proceso`. */

export type Propuesta = 'MANIOBRA' | 'VIGILAR' | 'DESCARTAR';

export type Motivo =
  | 'PROBABILIDAD_ALTA'
  | 'PROBABILIDAD_MEDIA'
  | 'PROBABILIDAD_BAJA'
  | 'PEOR_CASO_ALTO'
  | 'DATOS_IMPRECISOS'
  | 'SEPARADOS_EN_ALTURA'
  | 'CRUCE_LENTO';

export interface Objeto {
  norad: number;
  nombre: string;
  tipo: 'SATELITE' | 'COHETE' | 'RESTO' | 'DESCONOCIDO';
  edadDatosDias: number;
  radioM: number;
  /** De dónde sale el radio. */
  tamano: 'CATALOGO' | 'ESTIMADO' | 'RADAR' | 'SUPUESTO';
}

/** Plano del cruce: dónde pasa el otro objeto y las varianzas del error, en km y km². El eje `y` es casi la altura. */
export interface Plano {
  x: number;
  y: number;
  cxx: number;
  cxy: number;
  cyy: number;
}

export interface Alerta {
  id: string;
  principal: Objeto;
  otro: Objeto;
  tca: string;
  distanciaKm: number;
  alturaKm: number;
  velocidadKms: number;
  radioM: number;
  /** Nulas si el cruce es demasiado lento para el cálculo habitual. */
  probabilidad: number | null;
  peorCaso: number | null;
  /** De que acaben a menos de un kilómetro. */
  cerca: number | null;
  propuesta: Propuesta;
  motivos: Motivo[];
  plano: Plano;
  /** Primera pasada en que salió, si no es nueva. */
  desde: string | null;
  antes: {distanciaKm: number; propuesta: Propuesta} | null;
}

/** Una maniobra simulada para una alerta. Sin plan, ninguna de las probadas sirve. */
export interface Maniobra {
  alerta: string;
  plan: {
    impulso: {momento: string; metrosPorSegundo: number};
    vueltasAntes: number;
    probabilidad: number;
    /** Nula si ya no pasan a menos de 5 km. */
    distanciaKm: number | null;
    cambioAlturaKm: number;
    parejas: number;
    descartadas: number;
  } | null;
}

export interface Tramo {
  horas: number;
  deSocrates: number;
  deSocratesComparables: number;
  encontrados: number;
  propios: number;
  propiosComparables: number;
  deMas: number;
  distanciaMedianaM: number | null;
  distanciaMaximaM: number | null;
}

export interface Acierto {
  horas: number;
  cerradas: number;
  anunciadas: number;
  errorMedianoKm: number | null;
  cercanas: number;
  cercanasAvisadas: number;
  cercanasDescartadas: number;
}

export interface Bandeja {
  pasada: string;
  metodo: string;
  codigo: string;
  cribado: {objetos: number; vigilados: number; parejas: number; acercamientos: number; segundos: number};
  examen: {desde: string; objetos: number; objetosIguales: number; tramos: Tramo[]} | null;
  propuestas: Partial<Record<Propuesta, number>>;
  maniobras?: Maniobra[];
  registro: {pasadas: number; primera: string | null; predicciones: number};
  aciertos: Acierto[];
  alertas: Alerta[];
}

export interface Intento {
  momento: string;
  motivo: string | null;
}

/** Lo que se usa del resultado de `evaluacion/`. */
export interface Evaluacion {
  datos: {eventos: number; evaluables: number; graves: number};
  modelos: {modelo: string; precision_media: number; precision_media_ic: [number, number]; mejora?: number; mejora_ic?: [number, number]}[];
  decision: {coste: number; opciones: {nombre: string; gasto: number}[]; ahorro_ic: [number, number]}[];
}

export interface Aviso {
  dias: number;
  /** Logaritmo decimal de la probabilidad. */
  riesgo: number;
  distanciaM: number;
}

/** Un acercamiento real de los que publicó la ESA. */
export interface Caso {
  caso: number;
  avisos: Aviso[];
  probabilidadAlto: number;
  velocidadKms: number;
  final: number;
}

async function leer<T>(fichero: string, carpeta = 'datos'): Promise<T> {
  const respuesta = await fetch(`${carpeta}/${fichero}.json`, {cache: 'no-cache'});
  if (!respuesta.ok) {
    throw new Error(`${fichero}: respuesta ${respuesta.status}`);
  }
  return respuesta.json() as Promise<T>;
}

export const leerBandeja = () => leer<Bandeja>('bandeja');
export const leerEvaluacion = () => leer<Evaluacion>('resultado', 'evaluacion');
export const leerCasos = () => leer<Caso[]>('repeticion', 'evaluacion');
export const leerDescartadas = () => leer<Alerta[]>('descartadas');
let recorridos: Promise<Record<string, Recorrido> | null> | undefined;
/** Los caminos de cada cruce, para el globo. Se piden una vez, y solo si hacen falta. */
export const leerRecorridos = () =>
  (recorridos ??= leer<Record<string, Recorrido>>('globo').catch(() => {
    recorridos = undefined;
    return null;
  }));
/** Si no se puede leer, la web funciona igual: la fecha de los datos va en la bandeja. */
export const leerIntento = () => leer<Intento>('intento').catch(() => null);
