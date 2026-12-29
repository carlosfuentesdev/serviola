import {Injectable, signal} from '@angular/core';
import type {Alerta} from './datos';

const CLAVE = 'serviola.vistas';
const MAXIMO = 500;

/** Las alertas que el visitante ya ha mirado. Se queda en su navegador. */
@Injectable({providedIn: 'root'})
export class Vistas {
  private readonly marcas = signal<ReadonlySet<string>>(new Set(leer()));

  tiene(alerta: Alerta): boolean {
    return this.marcas().has(marca(alerta));
  }

  cambiar(alerta: Alerta): void {
    const nuevas = new Set(this.marcas());
    if (!nuevas.delete(marca(alerta))) nuevas.add(marca(alerta));
    this.marcas.set(nuevas);
    try {
      localStorage.setItem(CLAVE, JSON.stringify([...nuevas].slice(-MAXIMO)));
    } catch {
      // Sin almacenamiento, vale para esta visita.
    }
  }
}

/** Si la propuesta cambia, vuelve a contar como pendiente. */
const marca = (a: Alerta) => `${a.id} ${a.propuesta}`;

function leer(): string[] {
  try {
    const guardado: unknown = JSON.parse(localStorage.getItem(CLAVE) ?? '[]');
    return Array.isArray(guardado) ? guardado.filter((m) => typeof m === 'string') : [];
  } catch {
    return [];
  }
}
