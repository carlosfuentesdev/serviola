// Sirve lo compilado como lo hará GitHub Pages: bajo /serviola/ y sin nada más.
import {readFile} from 'node:fs/promises';
import {createServer} from 'node:http';
import {extname, join, normalize, sep} from 'node:path';

const RAIZ = join(import.meta.dirname, '..', 'dist', 'browser');
const TIPOS = {'.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml', '.woff2': 'font/woff2', '.json': 'application/json', '.xml': 'application/xml', '.jpg': 'image/jpeg', '.png': 'image/png', '.wasm': 'application/wasm'};

createServer(async (peticion, respuesta) => {
  const ruta = new URL(peticion.url, 'http://localhost').pathname.replace(/\/$/, '/index.html');
  const fichero = normalize(join(RAIZ, ruta.slice('/serviola'.length)));
  try {
    if (!ruta.startsWith('/serviola/') || !fichero.startsWith(RAIZ + sep)) throw new Error('fuera');
    const cuerpo = await readFile(fichero);
    respuesta.writeHead(200, {'Content-Type': TIPOS[extname(fichero)] ?? 'application/octet-stream'}).end(cuerpo);
  } catch {
    respuesta.writeHead(404).end();
  }
}).listen(4173, '127.0.0.1');
