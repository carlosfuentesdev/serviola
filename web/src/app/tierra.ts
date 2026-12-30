/**
 * La tierra firme en una cuadrícula de puntos a dos grados, un bit por punto: 90 filas de norte a sur, con menos puntos cuanto más cerca del polo.
 * Sale de comparar colores en la textura Natural Earth II, de dominio público, la misma que usa la página del globo.
 */
const MAPA =
  'AAAAAAgAAH4JAAP4gAAAL8ABAAB4+AAcQAG8fABH6AADHHgAJ//QP/uj4Dwv//+f/+ZwA+////1//+xhg+/////H//wRwAb/////8f//hggAd/////uAw/+HgAAd/////B' +
  'AAD/8PAAEd/////ggCAf/9+AAYn/////AwAAH/v/wACv//////ggAAB///8AAP///////gAAAA///yAAD///////8AAAAB/+/iAAB///////+AAAAAH/+/AAAD767////+' +
  'gAAAAD///AAAB4vBn////5oAAAAB///gAAAeX/+////+AAAAAAD//+AAAA8Sv+f///xCAAAAAAf//wAAADnAf9////5EAAAAAAP//wAAAAfwQ/////8XgAAAAAAf/+AAAA' +
  'B/xB/////+EAAAAAAAH//AAAAAf////////4AAAAAAAAH+CAAAAA////3////8AAAAAAAAC/AgAAAAf//9+f////gAAAAAAAAB8AAAAAA///9/Sf///QAAAAAAAAAvAwAA' +
  'AAf///3/B///6AAAAAAAAAAeIYAAAA////v/B/n9AAAAAAAQAAAfMDgAAAf///7/Afh+gAAAAAAAAAAA/AAAAAD////vwB4H4GAAAAAAAAAAAPgAAAAH////vABwD8EAAA' +
  'AAAAAAAABgAAAAH////8AA4BeDAAAAAAAAAAAAQcAAAA////+4AGADgYAAAAAAAAAAAA/+AAAD/////AAQBAEwAAAAAAAAAAAAf+AAAD////8AAQBADgAAAAAAAAAAAA//' +
  'gAADR///4AAALBwAAAAAAAAAAAAB//gAAAAf//gAAAFDgAAAAAAAAAAAAD//gAAAAf//AAAAHPuAAAAAAAAAAAAD//4AAAA//eAAAADPsYAAAAAAAAAAAD///AAAAf/8AA' +
  'AABnZvgAAAAAAAAAAH///wAAAf/4AAAABAIDwAAAAAAAAAAH///gAAAf/wAAAAB4AHwAAAAAAAAAAP///AAAB//gAAAAAKwNggAAAAAAAAA///wAAAH/8AAAAAAAAgAAAA' +
  'AAAAAAH//8AAAB//CAAAAAAOQAAAAAAAAAAD//8AAAB//iAAAAAB+YAAAAAAAAAAB//4AAAD/+cAAAAAP/wABAAAAAAAAD//AAAAf/DAAAAAD/8AAAAAAAAAAB//gAAAP/' +
  'DgAAAAP//AAAAAAAAAAD//AAAAP+GAAAAB//+AAAAAAAAAAP/AAAAD/hgAAAAf//gAAAAAAAAAf+AAAAD/AAAAAA//+AAAAAAAAAD/wAAAAfwAAAAAf//gAAAAAAAAD/gA' +
  'AAAfAAAAAA//8AAAAAAAAAf8AAAAHgAAAAAPD+AAAAAAAAAfgAAAAAAAAAAAgPwBAAAAAAAH4AAAAAAAAAAAADwAAAAAAAAfgAAAAAAAAAAAAAAIAAAAAAOAAAAAAAAAAA' +
  'AAQBgAAAAAB4AAAAAAAAAAAAQDAAAAAAHAAAAAAAAAAAAADAAAAAAHAAAAAAAAAAAAAAAAAAADgAAAAAAAAAAAAAAAAAAYAAAAAAAAAAAAAAAAABgAAAAAAAAAAAAAAAAD' +
  'AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAgAADB/+AAAAcAAL9//gAADgH////wAHcD////gH/h/' +
  '///D/8///8//////////////////8=';

/** Los puntos de tierra firme sobre una esfera de radio uno: x, y, z, x, y, z… */
export function tierraFirme(): Float32Array {
  const bits = Uint8Array.from(atob(MAPA), (c) => c.charCodeAt(0));
  const puntos: number[] = [];
  let bit = 0;
  for (let fila = 0; fila < 90; fila++) {
    const latitud = ((89 - 2 * fila) * Math.PI) / 180;
    const cuantos = Math.max(1, Math.round(180 * Math.cos(latitud)));
    for (let i = 0; i < cuantos; i++, bit++) {
      if (!(bits[bit >> 3]! & (128 >> (bit & 7)))) continue;
      const longitud = -Math.PI + ((i + 0.5) * 2 * Math.PI) / cuantos;
      puntos.push(Math.cos(latitud) * Math.cos(longitud), Math.cos(latitud) * Math.sin(longitud), Math.sin(latitud));
    }
  }
  return Float32Array.from(puntos);
}
