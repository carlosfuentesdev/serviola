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

// Dos sitios de Cesium usan estilos en línea y la CSP los bloquea: la hoja de los créditos, que aquí va en la página, y una prueba del
// navegador que se puede hacer sin atributo «style».
const CAMBIOS = [
  { fichero: /Scene[/\\]CreditDisplay\.js$/, antes: /^ {2}appendCss\(container\);$/m, despues: '' },
  {
    fichero: /Core[/\\]FeatureDetection\.js$/,
    antes: /canvas\.setAttribute\(\s*"style",\s*"image-rendering: -moz-crisp-edges;" \+ "image-rendering: pixelated;",?\s*\);/,
    despues: 'canvas.style.imageRendering = "pixelated";',
  },
]
const sinEstilosEnLinea = {
  name: 'sin-estilos-en-linea',
  setup(constructor) {
    for (const { fichero, antes, despues } of CAMBIOS) {
      constructor.onLoad({ filter: fichero }, ({ path }) => {
        const original = readFileSync(path, 'utf8')
        if (!antes.test(original)) throw new Error(`${path} ha cambiado: revisar los estilos en línea`)
        return { contents: original.replace(antes, despues), loader: 'js' }
      })
    }
  },
}

mkdirSync('dist/cesium', { recursive: true })
await build({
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
