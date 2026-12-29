import { cpSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { build } from 'esbuild'

const motor = 'node_modules/@cesium/engine'
// Sin conexiones a terceros. Todo lo que carga el globo sale de la propia web.
const politica = [
  "default-src 'none'",
  "script-src 'self'",
  "worker-src 'self' blob:",
  "style-src 'self'",
  "img-src 'self' blob: data:",
  "connect-src 'self'",
  "base-uri 'none'",
  "form-action 'none'",
].join('; ')

// Cesium mete una hoja de estilos en línea para los créditos, y la CSP la bloquea. Los créditos van en la propia página.
const sinEstilosEnLinea = {
  name: 'sin-estilos-en-linea',
  setup(constructor) {
    constructor.onLoad({ filter: /Scene[/\\]CreditDisplay\.js$/ }, ({ path }) => {
      const original = readFileSync(path, 'utf8')
      const contents = original.replace('  appendCss(container);', '')
      if (contents === original) throw new Error('CreditDisplay.js ha cambiado: revisar los estilos en línea')
      return { contents, loader: 'js' }
    })
  },
}

mkdirSync('dist/cesium', { recursive: true })
const { metafile } = await build({
  entryPoints: ['globo.js'],
  bundle: true,
  minify: true,
  format: 'esm',
  splitting: true,
  outdir: 'dist',
  external: ['fs', 'path', 'url', 'http', 'https', 'zlib'],
  // Descompresores de modelos 3D: usan WebAssembly al cargarse y aquí no hay modelos.
  alias: { '@spz-loader/core': './vacio.js', meshoptimizer: './vacio.js' },
  plugins: [sinEstilosEnLinea],
  metafile: true,
})
for (const carpeta of ['Assets', 'ThirdParty', 'Workers']) {
  cpSync(`${motor}/Build/${carpeta}`, `dist/cesium/${carpeta}`, { recursive: true })
}
writeFileSync('dist/globo.css', 'html,body,#globo,#globo canvas{margin:0;height:100%;width:100%;display:block}')
writeFileSync(
  'dist/index.html',
  `<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="${politica}">
<title>Sonda del globo</title>
<link rel="stylesheet" href="globo.css">
</head>
<body><div id="globo"></div><script type="module" src="globo.js"></script></body>
</html>`,
)

const wasm = Object.keys(metafile.inputs).filter((f) => f.includes('wasm') || f.includes('spz') || f.includes('meshopt'))
if (wasm.length) throw new Error(`Se ha colado WebAssembly: ${wasm.join(', ')}`)
