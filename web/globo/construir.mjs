// Añade a lo compilado la página del globo, que va aparte: pesa mucho más que la bandeja y necesita una política de seguridad propia.
import {cpSync, mkdirSync, readFileSync} from 'node:fs';
import {join} from 'node:path';
import {build} from 'esbuild';

const AQUI = import.meta.dirname;
const DESTINO = join(AQUI, '..', 'dist', 'browser');
const paquete = (nombre) => join(AQUI, '..', 'node_modules', nombre);

// Dos sitios de Cesium usan estilos en línea y la política los bloquea: la hoja de los créditos, que aquí va en la página, y una prueba
// del navegador que se puede hacer sin el atributo «style».
const CAMBIOS = [
  {fichero: /Scene[/\\]CreditDisplay\.js$/, antes: /^ {2}appendCss\(container\);$/m, despues: ''},
  {
    fichero: /Core[/\\]FeatureDetection\.js$/,
    antes: /canvas\.setAttribute\(\s*"style",\s*"image-rendering: -moz-crisp-edges;" \+ "image-rendering: pixelated;",?\s*\);/,
    despues: 'canvas.style.imageRendering = "pixelated";',
  },
];

mkdirSync(join(DESTINO, 'globo', 'cesium'), {recursive: true});
await build({
  entryPoints: [join(AQUI, 'globo.ts')],
  bundle: true,
  minify: true,
  format: 'esm',
  target: 'es2022',
  splitting: true,
  outdir: join(DESTINO, 'globo'),
  external: ['fs', 'path', 'url', 'http', 'https', 'zlib'],
  // Descompresores de modelos 3D: usan WebAssembly al cargarse y aquí no hay modelos.
  alias: {'@spz-loader/core': join(AQUI, 'vacio.js'), meshoptimizer: join(AQUI, 'vacio.js')},
  plugins: [
    {
      name: 'sin-estilos-en-linea',
      setup(constructor) {
        for (const {fichero, antes, despues} of CAMBIOS) {
          constructor.onLoad({filter: fichero}, ({path}) => {
            const original = readFileSync(path, 'utf8');
            if (!antes.test(original)) throw new Error(`${path} ha cambiado: revisar los estilos en línea`);
            return {contents: original.replace(antes, despues), loader: 'js'};
          });
        }
      },
    },
  ],
});
const motor = join(paquete('@cesium/engine'), 'Build');
for (const carpeta of ['Assets', 'ThirdParty', 'Workers']) cpSync(join(motor, carpeta), join(DESTINO, 'globo', 'cesium', carpeta), {recursive: true});
cpSync(
  join(paquete('@fontsource-variable/atkinson-hyperlegible-next'), 'files', 'atkinson-hyperlegible-next-latin-wght-normal.woff2'),
  join(DESTINO, 'globo', 'letra.woff2'),
);
for (const fichero of ['resultado.json', 'repeticion.json']) {
  cpSync(join(AQUI, '..', '..', 'docs', 'evaluacion', fichero), join(DESTINO, 'evaluacion', fichero));
}
cpSync(join(AQUI, 'globo.css'), join(DESTINO, 'globo', 'globo.css'));
cpSync(join(AQUI, 'globo.html'), join(DESTINO, 'globo.html'));
