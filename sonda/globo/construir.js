import { cpSync, mkdirSync, writeFileSync } from 'node:fs'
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

mkdirSync('dist/cesium', { recursive: true })
await build({
  entryPoints: ['globo.js'],
  bundle: true,
  minify: true,
  format: 'esm',
  splitting: true,
  outdir: 'dist',
  external: ['fs', 'path', 'url', 'http', 'https', 'zlib'],
  loader: { '.wasm': 'file' },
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
