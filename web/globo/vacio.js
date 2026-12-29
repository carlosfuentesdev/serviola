// Sustituye a los descompresores de modelos 3D de Cesium. Si algo los llegara a usar, falla con un mensaje claro.
const noHaceFalta = () => {
  throw new Error('Este globo no carga modelos 3D')
}
export const loadSpz = noHaceFalta
export const MeshoptDecoder = { ready: Promise.resolve(), supported: false, decodeVertexBuffer: noHaceFalta, decodeIndexBuffer: noHaceFalta }
