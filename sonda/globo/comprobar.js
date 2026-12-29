// Abre el globo en Chromium con la CSP puesta: ninguna infracción, ninguna petición fuera y algo dibujado.
import { createReadStream, existsSync, readdirSync, statSync } from 'node:fs'
import { createServer } from 'node:http'
import { extname, join, normalize } from 'node:path'
import { chromium } from 'playwright'

const tipos = {
  '.html': 'text/html',
  '.js': 'text/javascript',
  '.css': 'text/css',
  '.json': 'application/json',
  '.jpg': 'image/jpeg',
  '.png': 'image/png',
  '.xml': 'application/xml',
  '.wasm': 'application/wasm',
}
const servidor = createServer((peticion, respuesta) => {
  const pedida = normalize(new URL(peticion.url, 'http://x').pathname).replace(/^[/\\]+/, '')
  const ruta = join('dist', pedida || 'index.html')
  if (!existsSync(ruta) || statSync(ruta).isDirectory()) {
    respuesta.writeHead(404).end()
    return
  }
  respuesta.writeHead(200, { 'content-type': tipos[extname(ruta)] ?? 'application/octet-stream' })
  createReadStream(ruta).pipe(respuesta)
}).listen(4174)

const navegador = await chromium.launch({ args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] })
const pagina = await navegador.newPage({ viewport: { width: 900, height: 700 } })
const problemas = []
const fuera = []
const cuerpos = []
pagina.on('console', (m) => m.type() === 'error' && problemas.push(m.text()))
pagina.on('pageerror', (e) => problemas.push(String(e)))
pagina.on('request', (r) => !/^(http:\/\/localhost:4174|blob:|data:)/.test(r.url()) && fuera.push(r.url()))
pagina.on('response', (r) => r.url().startsWith('http') && cuerpos.push(r.body().then((b) => b.length, () => 0)))

const inicio = Date.now()
await pagina.goto('http://localhost:4174/')
const listo = await pagina.waitForSelector('body[data-listo]', { timeout: 60_000 }).then(() => true, () => false)
const segundos = (Date.now() - inicio) / 1000
await pagina.screenshot({ path: 'globo.png' })
const bytes = (await Promise.all(cuerpos)).reduce((a, b) => a + b, 0)
await navegador.close()
servidor.close()

const codigo = readdirSync('dist')
  .filter((f) => f.endsWith('.js'))
  .reduce((n, f) => n + statSync(join('dist', f)).size, 0)
console.log('| Medida | Valor |\n|---|---:|')
console.log(`| Globo dibujado con la CSP | ${listo ? 'sí' : 'no'} |`)
console.log(`| Segundos hasta verse, sin tarjeta gráfica | ${segundos.toFixed(1)} |`)
console.log(`| Código del globo, sin comprimir | ${(codigo / 1e6).toFixed(2)} MB |`)
console.log(`| Total cargado, sin comprimir | ${(bytes / 1e6).toFixed(2)} MB |`)
console.log(`| Peticiones a terceros | ${fuera.length} |`)
console.log(`| Errores en la consola | ${problemas.length} |\n`)
for (const p of [...problemas, ...fuera].slice(0, 15)) console.log(`- ${p.slice(0, 300)}`)
process.exit(listo && !problemas.length && !fuera.length ? 0 : 1)
