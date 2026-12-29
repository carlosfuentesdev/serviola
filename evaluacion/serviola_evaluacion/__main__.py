"""Repite la evaluación con los avisos de la ESA.

    python -m serviola_evaluacion --datos ../datos/esa --salida ../docs/evaluacion

Todo se decide con validación cruzada. `--oficial` mira además la prueba oficial, que solo se consulta con la configuración ya cerrada.
"""

import argparse
import json
import platform
from datetime import UTC, datetime
from importlib.metadata import version
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.model_selection import StratifiedGroupKFold

from . import datos, geometria, metricas, modelos
from .datos import ALTO, CORTE_DIAS
from .informe import escribir

PARTES = 5
SEMILLA = 0
COSTES = (10, 30, 100, 300, 1000)
"""Cuántas revisiones de más se aceptan por no perder una alerta grave."""
ANTELACIONES = (5.0, 4.0, 3.0, 2.0)


def partes(grave, grupos, cuantas=PARTES):
    return StratifiedGroupKFold(cuantas, shuffle=True, random_state=SEMILLA).split(np.zeros(len(grave)), grave, grupos)


def nota_fuera(modelo, ahora, final, grupos):
    """La nota de cada evento, dada siempre por un modelo que no lo ha visto."""
    grave = (final.risk >= ALTO).to_numpy()
    nota = np.empty(len(ahora))
    for ajuste, prueba in partes(grave, grupos, 4):
        nota[prueba] = modelo.ajustar(ahora.iloc[ajuste], final.iloc[ajuste]).predecir(ahora.iloc[prueba])
    return nota


def validar(ahora, final, grupos):
    grave = (final.risk >= ALTO).to_numpy()
    real = final.risk.to_numpy()
    notas = {m.nombre: np.empty(len(ahora)) for m in modelos.todos()}
    riesgos = {m.nombre: np.empty(len(ahora)) for m in modelos.todos()}
    intervalo = np.empty((len(ahora), 2))
    for ajuste, prueba in partes(grave, grupos):
        a, f, p = ahora.iloc[ajuste], final.iloc[ajuste], ahora.iloc[prueba]
        for modelo in modelos.todos():
            if isinstance(modelo, modelos.LineaBase):
                umbral = ALTO
            else:
                # El corte también sale solo del entrenamiento, y con notas de eventos que el modelo no había visto.
                umbral = metricas.umbral_f2(grave[ajuste], nota_fuera(modelo, a, f, grupos[ajuste]))
            nota = modelo.ajustar(a, f).predecir(p)
            notas[modelo.nombre][prueba] = nota
            riesgos[modelo.nombre][prueba] = np.maximum(p.risk, ALTO - 0.001) if umbral == ALTO else modelos.como_riesgo(nota >= umbral, p)
            if isinstance(modelo, modelos.Fisico):
                intervalo[prueba] = modelo.intervalo(p)
    return grave, real, notas, riesgos, intervalo


def comparar(grave, real, notas, riesgos, grupos):
    base = modelos.LineaBase.nombre
    tabla = []
    for nombre, nota in notas.items():
        fila = {
            "modelo": nombre,
            "precision_media": metricas.precision_media(grave, nota),
            "precision_media_ic": metricas.remuestrear(
                grupos, lambda k, n=nota: metricas.precision_media(grave[k], n[k]) if grave[k].any() else None
            ),
            "reto": metricas.del_reto(real, riesgos[nombre]),
            "trabajo": [metricas.trabajo(grave, nota, c) for c in (0.9, 0.95)],
        }
        if nombre != base:
            fila["mejora"] = fila["precision_media"] - metricas.precision_media(grave, notas[base])
            fila["mejora_ic"] = metricas.remuestrear(
                grupos,
                lambda k, n=nota: metricas.precision_media(grave[k], n[k]) - metricas.precision_media(grave[k], notas[base][k])
                if grave[k].any()
                else None,
            )
        tabla.append(fila)
    return tabla


def cobertura(ahora, real, intervalo):
    """Cuántas veces acaba dentro del intervalo del 90 %. El segundo grupo es el que importa: los que hoy no son despreciables."""
    final = np.maximum(real, modelos.SUELO)
    dentro = (final >= intervalo[:, 0]) & (final <= intervalo[:, 1])
    vivos = ahora.risk.to_numpy() >= -8
    return [
        {"grupo": nombre, "eventos": int(m.sum()), "dentro": float(dentro[m].mean()), "anchura": float(np.median(np.diff(intervalo[m])))}
        for nombre, m in (("Todos", np.ones(len(real), bool)), ("Riesgo de hoy mayor que 1 entre 100 millones", vivos))
    ]


def decidir(grave, notas, grupos):
    """Coste medio de cada forma de decidir, en revisiones por cada mil alertas."""
    base, fisico = notas[modelos.LineaBase.nombre], notas[modelos.Fisico.nombre]
    filas = []
    for coste in COSTES:
        opciones = {"fijo": base >= ALTO, "costes": fisico >= 1 / coste}
        gasto = {n: revisar + coste * (grave & ~revisar) for n, revisar in opciones.items()}
        filas.append(
            {
                "coste": coste,
                "opciones": [
                    {"nombre": n, "revisar": float(r.mean()), "perdidas": int((grave & ~r).sum()), "gasto": float(1000 * gasto[n].mean())}
                    for n, r in opciones.items()
                ],
                "ahorro_ic": metricas.remuestrear(grupos, lambda k, g=gasto: 1000 * float((g["fijo"][k] - g["costes"][k]).mean())),
            }
        )
    return filas


def recalcular(avisos):
    """Nuestra probabilidad frente a la que dio la ESA, en todos los avisos que traen los datos para calcularla. En factores de diez."""
    utiles = avisos[avisos.risk > -29].dropna(subset=[*datos.GEOMETRIA, "risk"])
    m, c = geometria.plano(utiles)
    s, rho = geometria.sigmas(c)
    bien = np.isfinite(s).all(1) & (s > 0).all(1)
    utiles, m, s, rho = utiles[bien], m[bien], s[bien], rho[bien]
    suya, radio = utiles.risk.to_numpy(), ((utiles.t_span + utiles.c_span) / 2).to_numpy()
    grave = suya >= ALTO
    trozos = [slice(i, i + 2000) for i in range(0, len(suya), 2000)]
    exacta = np.concatenate([geometria.log_probabilidad_exacta(m[k], s[k], rho[k], radio[k]) for k in trozos]) - suya
    corta = geometria.log_probabilidad(m, s, rho, radio) - suya

    # Si todos los avisos de un evento se desvían lo mismo, lo que cambia es el tamaño supuesto y no el cálculo.
    lejos = grave & (np.abs(exacta) >= 0.05)
    por_evento = pd.Series(exacta[lejos]).groupby(utiles.event_id.to_numpy()[lejos])
    constante = ((por_evento.transform("std") < 0.03) & (por_evento.transform("size") > 2)).mean() if lejos.any() else 0.0
    return {
        "formulas": [
            {"formula": n, "grupo": g, "avisos": int(k.sum()), "a_005": float((np.abs(d[k]) < 0.05).mean()), "a_03": float((np.abs(d[k]) < 0.3).mean())}
            for n, d in (("Exacta", exacta), ("Corta", corta))
            for g, k in (("Todos", np.ones(len(suya), bool)), ("Graves", grave))
        ],
        "lejos_por_tamano": float(constante),
    }


def esperar(avisos, final):
    """Cuánto trabajo cuesta decidir antes, conservando nueve de cada diez alertas graves."""
    por_dia = {d: datos.en_corte(avisos, d) for d in ANTELACIONES}
    comunes = final.index
    for corte in por_dia.values():
        comunes = comunes.intersection(corte.index)
    grave = (final.risk[comunes] >= ALTO).to_numpy()
    return [
        {"dias": d, **metricas.trabajo(grave, modelos.LineaBase().predecir(corte.loc[comunes]), 0.9), "eventos": len(comunes)}
        for d, corte in por_dia.items()
    ]


def repeticion(avisos, ahora, final, notas, cuantos=12):
    """Casos para repetir en la web: los que acabaron mal y los que más lo parecían sin serlo, elegidos con una regla fija."""
    p = pd.Series(notas[modelos.Fisico.nombre], ahora.index)
    grave = final.risk >= ALTO
    azar = np.random.default_rng(SEMILLA)
    mal = azar.choice(ahora.index[grave], cuantos, replace=False)
    dudosos = ahora.index[~grave & (ahora.risk >= -7)]
    bien = azar.choice(dudosos, cuantos, replace=False)
    elegidos = azar.permutation(np.r_[mal, bien])
    casos = []
    for numero, evento in enumerate(elegidos, 1):
        serie = avisos[avisos.event_id == evento].sort_values("time_to_tca", ascending=False)
        casos.append(
            {
                "caso": numero,
                "avisos": [
                    {"dias": round(a.time_to_tca, 2), "riesgo": round(max(a.risk, modelos.SUELO), 2), "distanciaM": round(a.miss_distance)}
                    for a in serie.itertuples()
                ],
                "probabilidadAlto": round(float(min(p[evento], 1)), 3),
                "velocidadKms": round(ahora.relative_speed[evento] / 1000, 1),
                "final": round(float(max(final.risk[evento], modelos.SUELO)), 2),
            }
        )
    return casos


def oficial(ahora, final, avisos_prueba, solucion):
    prueba = datos.en_corte(avisos_prueba, CORTE_DIAS)
    real = solucion.set_index("event_id").risk
    comunes = prueba.index.intersection(real.index)
    prueba, real = prueba.loc[comunes], real.loc[comunes].to_numpy()
    grave = (final.risk >= ALTO).to_numpy()
    grupos = datos.grupos(ahora)
    notas, riesgos = {}, {}
    for modelo in modelos.todos():
        base = isinstance(modelo, modelos.LineaBase)
        umbral = ALTO if base else metricas.umbral_f2(grave, nota_fuera(modelo, ahora, final, grupos))
        nota = modelo.ajustar(ahora, final).predecir(prueba)
        notas[modelo.nombre] = nota
        riesgos[modelo.nombre] = np.maximum(prueba.risk.to_numpy(), ALTO - 0.001) if base else modelos.como_riesgo(nota >= umbral, prueba)
    return {
        "eventos": len(comunes),
        "de": len(solucion),
        "graves": int((real >= ALTO).sum()),
        "modelos": comparar(real >= ALTO, real, notas, riesgos, datos.grupos(prueba)),
    }


def principal():
    opciones = argparse.ArgumentParser(prog="serviola_evaluacion", description=__doc__.splitlines()[0])
    opciones.add_argument("--datos", type=Path, required=True)
    opciones.add_argument("--salida", type=Path, required=True)
    opciones.add_argument("--codigo", default="local")
    opciones.add_argument("--oficial", action="store_true")
    o = opciones.parse_args()

    csv = datos.descargar(o.datos)
    avisos = datos.leer(csv, "train_data")
    ahora, final = datos.en_corte(avisos, CORTE_DIAS), datos.finales(avisos)
    comunes = ahora.index.intersection(final.index)
    ahora, final = ahora.loc[comunes], final.loc[comunes]
    grupos = datos.grupos(ahora)

    grave, real, notas, riesgos, intervalo = validar(ahora, final, grupos)
    resultado = {
        "fecha": datetime.now(UTC).strftime("%Y-%m-%d"),
        "codigo": o.codigo,
        "entorno": {"python": platform.python_version(), **{p: version(p) for p in ("numpy", "pandas", "scikit-learn", "lightgbm")}},
        "datos": {
            "avisos": len(avisos),
            "eventos": int(avisos.event_id.nunique()),
            "evaluables": len(ahora),
            "graves": int(grave.sum()),
            "grupos": int(grupos.max() + 1),
        },
        "modelos": comparar(grave, real, notas, riesgos, grupos),
        "calibracion": {n: metricas.calibracion(grave, notas[n]) for n in (modelos.Fisico.nombre, modelos.Arboles.nombre)},
        "cobertura": cobertura(ahora, real, intervalo),
        "decision": decidir(grave, notas, grupos),
        "esperar": esperar(avisos, final),
        "recalculo": recalcular(avisos),
    }
    if o.oficial:
        resultado["oficial"] = oficial(ahora, final, datos.leer(csv, "test_data"), datos.leer(csv, "test_data_private"))

    o.salida.mkdir(parents=True, exist_ok=True)
    (o.salida / "resultado.json").write_text(json.dumps(resultado, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    (o.salida / "repeticion.json").write_text(
        json.dumps(repeticion(avisos, ahora, final, notas), ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8"
    )
    texto = escribir(resultado)
    (o.salida / "informe.md").write_text(texto, encoding="utf-8")
    print(texto)


if __name__ == "__main__":
    principal()
