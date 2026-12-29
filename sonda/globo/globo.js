import {
  Cartesian3,
  CesiumWidget,
  Color,
  Credit,
  CreditDisplay,
  ImageryLayer,
  Ion,
  PointPrimitiveCollection,
  PolylineCollection,
  TileMapServiceImageryProvider,
  buildModuleUrl,
} from '@cesium/engine'

buildModuleUrl.setBaseUrl('./cesium/')
Ion.defaultAccessToken = ''
CreditDisplay.cesiumCredit = new Credit('CesiumJS', true)

const textura = await TileMapServiceImageryProvider.fromUrl(buildModuleUrl('Assets/Textures/NaturalEarthII'))
const globo = new CesiumWidget('globo', { baseLayer: new ImageryLayer(textura) })
const puntos = globo.scene.primitives.add(new PointPrimitiveCollection())
puntos.add({ position: Cartesian3.fromDegrees(-3.7, 40.4, 550_000), color: Color.YELLOW, pixelSize: 12 })
const lineas = globo.scene.primitives.add(new PolylineCollection())
lineas.add({
  positions: Array.from({ length: 200 }, (_, i) => Cartesian3.fromDegrees(-60 + i * 0.6, -40 + i * 0.6, 550_000)),
  width: 2,
})
globo.camera.setView({ destination: Cartesian3.fromDegrees(-3.7, 40.4, 12_000_000) })
globo.scene.postRender.addEventListener(() => {
  if (globo.scene.globe.tilesLoaded) document.body.dataset.listo = 'si'
})
