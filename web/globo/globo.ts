import {ArcType, Cartesian3, Color} from '@cesium/core';
import {
  buildModuleUrl,
  CesiumWidget,
  Credit,
  CreditDisplay,
  ImageryLayer,
  Ion,
  Material,
  PointPrimitiveCollection,
  PolylineCollection,
  TileMapServiceImageryProvider,
} from '@cesium/engine';
import {contar, posicion, type Recorrido} from './interpolar.ts';

const COLORES = [Color.fromCssColorString('#ff9466'), Color.fromCssColorString('#e3ebea')] as const;
/** Media vuelta a la Tierra en diez segundos. */
const VELOCIDAD = 270;

const elegir = <T extends HTMLElement>(id: string) => document.getElementById(id) as T;
const estado = elegir('estado');
const mando = elegir<HTMLInputElement>('minuto');
const boton = elegir<HTMLButtonElement>('mover');

const enMetros = (km: readonly number[]) => new Cartesian3(km[0]! * 1000, km[1]! * 1000, km[2]! * 1000);

async function buscar(): Promise<Recorrido | undefined> {
  const respuesta = await fetch('datos/globo.json');
  if (!respuesta.ok) return undefined;
  const todos = (await respuesta.json()) as Record<string, Recorrido>;
  const id = decodeURIComponent(location.hash.slice(1));
  return Object.hasOwn(todos, id) ? todos[id] : undefined;
}

async function dibujar(r: Recorrido): Promise<void> {
  const [uno, otro] = r.nombres;
  elegir('titulo').textContent = `${uno} y ${otro}`;
  document.title = `${uno} y ${otro} en el globo · Serviola`;
  elegir('uno').textContent = uno;
  elegir('otro').textContent = otro;
  elegir('globo').setAttribute('aria-label', `La Tierra, con el camino de ${uno} y el de ${otro}. Se cruzan en el centro.`);

  // Los tipos de Cesium no traen esta función.
  (buildModuleUrl as unknown as {setBaseUrl(base: string): void}).setBaseUrl('./globo/cesium/');
  Ion.defaultAccessToken = '';
  CreditDisplay.cesiumCredit = new Credit('CesiumJS', true);
  const textura = await TileMapServiceImageryProvider.fromUrl(buildModuleUrl('Assets/Textures/NaturalEarthII'));
  const globo = new CesiumWidget('globo', {
    baseLayer: new ImageryLayer(textura),
    creditContainer: 'creditos',
    requestRenderMode: true,
    maximumRenderTimeChange: Infinity,
  });
  const {scene: escena, camera: camara} = globo;

  const lineas = escena.primitives.add(new PolylineCollection()) as PolylineCollection;
  const puntos = escena.primitives.add(new PointPrimitiveCollection()) as PointPrimitiveCollection;
  const limite = Number(mando.max) * 60;
  const marcas = r.km.map((km, i) => {
    const color = COLORES[i]!;
    lineas.add({
      positions: Array.from({length: 181}, (_, k) => enMetros(posicion(km, r.pasoSegundos, -limite + (k * limite) / 90))),
      width: 2,
      material: Material.fromType('Color', {color: color.withAlpha(0.75)}),
      arcType: ArcType.NONE,
    });
    return puntos.add({color, pixelSize: i === 0 ? 14 : 9, outlineColor: Color.BLACK, outlineWidth: 2});
  });

  const colocar = () => {
    const segundos = Number(mando.value) * 60;
    marcas.forEach((m, i) => (m.position = enMetros(posicion(r.km[i]!, r.pasoSegundos, segundos))));
    const frase = contar(r, segundos);
    estado.textContent = frase;
    mando.setAttribute('aria-valuetext', frase);
    escena.requestRender();
  };

  const centro = enMetros(posicion(r.km[0], r.pasoSegundos, 0));
  const lejos = innerWidth < 600 ? 22_000_000 : 25_000_000;
  camara.setView({destination: Cartesian3.multiplyByScalar(Cartesian3.normalize(centro, new Cartesian3()), lejos, new Cartesian3())});

  let reloj = 0;
  const parar = () => {
    cancelAnimationFrame(reloj);
    reloj = 0;
    boton.textContent = 'Mover';
  };
  boton.addEventListener('click', () => {
    if (reloj) return parar();
    if (Number(mando.value) >= Number(mando.max)) mando.value = mando.min;
    boton.textContent = 'Parar';
    let minuto = Number(mando.value);
    let antes = performance.now();
    const avanzar = (ahora: number) => {
      minuto += ((ahora - antes) / 60_000) * VELOCIDAD;
      antes = ahora;
      mando.value = String(minuto);
      colocar();
      if (minuto >= Number(mando.max)) parar();
      else reloj = requestAnimationFrame(avanzar);
    };
    reloj = requestAnimationFrame(avanzar);
  });
  mando.addEventListener('input', () => {
    parar();
    colocar();
  });

  colocar();
  elegir('mandos').hidden = false;
  const quitar = escena.postRender.addEventListener(() => {
    if (!escena.globe.tilesLoaded) return;
    document.body.dataset['listo'] = 'si';
    quitar();
  });
}

addEventListener('hashchange', () => location.reload());

try {
  const recorrido = await buscar();
  if (recorrido) await dibujar(recorrido);
  else estado.textContent = 'Este cruce ya no está en la bandeja, o sus datos aún no se han publicado.';
} catch {
  estado.textContent = 'No se ha podido dibujar el globo. Hace falta un navegador con gráficos en 3D (WebGL).';
}
