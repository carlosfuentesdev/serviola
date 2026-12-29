"""Con datos públicos, ¿qué forma de ordenar acierta más qué cruces acabarán cerca?

    python -m serviola_evaluacion.hoy --datos carpeta --salida ../docs/hoy

La carpeta la escribe el módulo Java `historico`. Se aprende con las primeras fechas y se mide con las últimas.
"""

import argparse
import json
from datetime import UTC, datetime
from pathlib import Path

import numpy as np
import pandas as pd
from sklearn.ensemble import HistGradientBoostingClassifier

from . import metricas
from .informe import _ic, _n, _pc, _tabla

CERCA_KM = 1.0
"""Un cruce «acaba cerca» si la última foto anterior lo deja a menos de esto."""

SEPARACION_DIAS = 5
"""Hueco entre lo último que se aprende y lo primero que se mide, para que ningún cruce caiga a los dos lados."""

SORTEOS = 4000
NOMBRES = {
    "distancia": "La distancia prevista no cambia",
    "probabilidad": "Probabilidad de choque",
    "peor_caso": "Peor caso",
    "fisico": "Modelo físico",
    "aprendido": "Árboles potenciados (scikit-learn)",
}
BASE = "distancia"
VARIABLES = ["antelacion", "starlink", "distancia", "altura", "lado", "cxx", "cxy", "cyy", "velocidad", "edad", "edad_otro", "fisico"]


def fisico(d):
    """Probabilidad de acabar a menos de un kilómetro si el error de los datos es el medido, sorteando posiciones."""
    azar = np.random.default_rng(0)
    z = azar.normal(size=(SORTEOS, 2))
    sx = np.sqrt(d.cxx.to_numpy())
    b = d.cxy.to_numpy() / sx
    sy = np.sqrt(np.maximum(d.cyy.to_numpy() - b**2, 1e-12))
    p = np.empty(len(d))
    for i in range(0, len(d), 1000):
        k = slice(i, i + 1000)
        x = d.lado.to_numpy()[k, None] + sx[k, None] * z[:, 0]
        y = d.altura.to_numpy()[k, None] + b[k, None] * z[:, 0] + sy[k, None] * z[:, 1]
        p[k] = (x**2 + y**2 < CERCA_KM**2).mean(1)
    return p


def leer(carpeta):
    d = pd.read_csv(carpeta / "cruces.csv", parse_dates=["foto"])
    todas = len(d)
    # Si la última foto traía los mismos datos, no hay nada que predecir.
    d = d[d.datos_nuevos & (d.dias_final < 1.5)].reset_index(drop=True)
    d["fisico"] = fisico(d)
    d["cerca"] = d.final < CERCA_KM
    corte = d.foto[d.entrenamiento].max()
    d["prueba"] = d.foto > corte + pd.Timedelta(days=SEPARACION_DIAS)
    return d, todas


def variables(d):
    x = d[VARIABLES].astype(float)
    x["altura"], x["lado"] = x.altura.abs(), x.lado.abs()
    return x


def medir(d):
    aprende, prueba = d[d.entrenamiento], d[d.prueba].copy()
    modelo = HistGradientBoostingClassifier(
        learning_rate=0.03, max_iter=300, max_leaf_nodes=7, min_samples_leaf=60, l2_regularization=5.0, early_stopping=False, random_state=0
    )
    modelo.fit(variables(aprende), aprende.cerca)
    prueba["aprendido"] = modelo.predict_proba(variables(prueba))[:, 1]
    resultado = {}
    for antelacion, t in prueba.groupby("antelacion"):
        cerca = t.cerca.to_numpy()
        # Los cruces de una misma pareja se parecen: se sortean parejas enteras.
        parejas = pd.factorize(t.principal.astype(str) + "-" + t.otro.astype(str))[0]
        notas = {n: (-t[n] if n == BASE else t[n]).to_numpy() for n in NOMBRES}
        filas = []
        for nombre, nota in notas.items():
            fila = {
                "modelo": nombre,
                "precision_media": metricas.precision_media(cerca, nota),
                "trabajo": metricas.trabajo(cerca, nota, 0.9),
            }
            if nombre != BASE:
                fila["mejora"] = fila["precision_media"] - metricas.precision_media(cerca, notas[BASE])
                fila["mejora_ic"] = metricas.remuestrear(
                    parejas,
                    lambda k, n=nota, c=cerca, b=notas[BASE]: metricas.precision_media(c[k], n[k]) - metricas.precision_media(c[k], b[k]) if c[k].any() else None,
                    veces=1000,
                )
            if nombre == "aprendido":
                # Un modelo aprendido solo se queda si le gana también al físico, que es más simple.
                fila["mejora_sobre_fisico"] = fila["precision_media"] - metricas.precision_media(cerca, notas["fisico"])
                fila["mejora_sobre_fisico_ic"] = metricas.remuestrear(
                    parejas,
                    lambda k, n=nota, c=cerca, b=notas["fisico"]: metricas.precision_media(c[k], n[k]) - metricas.precision_media(c[k], b[k]) if c[k].any() else None,
                    veces=1000,
                )
            filas.append(fila)
        resultado[int(antelacion)] = {
            "cruces": len(t),
            "cerca": int(cerca.sum()),
            "prometian_estar_cerca": int((t.distancia < CERCA_KM).sum()),
            "de_esos_acertaron": int((t.cerca & (t.distancia < CERCA_KM)).sum()),
            "cambio_mediano_km": float((t.final - t.distancia).abs().median()),
            "modelos": filas,
            "calibracion": {n: metricas.calibracion(cerca, notas[n]) for n in ("fisico", "aprendido")},
        }
    return resultado, prueba


def informe(r):
    partes = [
        "# Los datos públicos, medidos con su historia",
        f"Ejecutado el {r['fecha']} con el código `{r['codigo'][:7]}`. Con una foto diaria del catálogo, del {r['desde']} al {r['hasta']}, se ha reconstruido qué se "
        f"habría dicho de cada cruce uno y tres días antes. «Lo que pasó» es lo que decía la última foto anterior al cruce, no una medida.",
        f"- {_n(r['cruces'], 0)} previsiones; {_n(r['utiles'], 0)} sirven, porque los datos de los dos objetos se renovaron después.\n"
        f"- Se aprende con las {_n(r['aprende'], 0)} primeras y se mide con las {_n(r['mide'], 0)} últimas, desde el {r['prueba_desde']}.\n"
        "- Solo hay satélites activos: el histórico no trae restos ni cohetes.",
        "## Cuánto se equivocan los datos",
        "Diferencia típica entre lo que decía un dato y lo que dijo otro más nuevo, en kilómetros. El 68 % de los casos queda por debajo.",
        _tabla(
            ["Objetos", "Días después", "Casos", "En altura", "A lo largo de la órbita", "De lado"],
            [
                ["Starlink" if e["grupo"] == "STARLINK" else "Los demás", _n(e["dias"], 1), _n(e["casos"], 0), _n(e["altura"], 2), _n(e["avance"], 1), _n(e["lado"], 2)]
                for e in r["error"]
            ],
        ),
        "## Qué forma de ordenar acierta más",
        "Se trata de poner delante los cruces que acaban a menos de un kilómetro. «Margen» es el de la mejora sobre suponer que la distancia no cambia.",
    ]
    for dias, a in r["antelaciones"].items():
        partes += [
            f"### {'Un día' if dias == 1 else f'{dias} días'} antes",
            f"{_n(a['cruces'], 0)} cruces; {_n(a['cerca'], 0)} acabaron cerca. De los {_n(a['prometian_estar_cerca'], 0)} que lo prometían, lo hicieron "
            f"{_n(a['de_esos_acertaron'], 0)}. La distancia cambió {_n(a['cambio_mediano_km'], 1)} km de mediana.",
            _tabla(
                ["Orden", "Precisión media", "Mejora", "Margen del 95 %", "Hay que revisar para conservar el 90 %"],
                [
                    [NOMBRES[m["modelo"]], _n(m["precision_media"])]
                    + ([_n(m["mejora"]), _ic(m["mejora_ic"])] if "mejora" in m else ["", ""])
                    + [_pc(m["trabajo"]["revisar"])]
                    for m in a["modelos"]
                ],
            ),
            f"Los árboles, frente al modelo físico: {_n(a['modelos'][-1]['mejora_sobre_fisico'])} ({_ic(a['modelos'][-1]['mejora_sobre_fisico_ic'])}).",
            *(
                f"¿Son de fiar las probabilidades? {NOMBRES[n]}:\n\n"
                + _tabla(
                    ["Prevista", "Cruces", "Media prevista", "Ocurrió"],
                    [[f"{_n(100 * t['desde'], 1)} a {_pc(t['hasta'])}", _n(t["eventos"], 0), _pc(t["previsto"]), _pc(t["real"])] for t in c],
                )
                for n, c in a["calibracion"].items()
            ),
        ]
    partes.append("Fotos del catálogo: [jtmiclat/celestrak-historical](https://github.com/jtmiclat/celestrak-historical), con datos de CelesTrak.")
    return "\n\n".join(partes) + "\n"


def principal():
    opciones = argparse.ArgumentParser(prog="serviola_evaluacion.hoy", description=__doc__.splitlines()[0])
    opciones.add_argument("--datos", type=Path, required=True)
    opciones.add_argument("--salida", type=Path, required=True)
    opciones.add_argument("--codigo", default="local")
    o = opciones.parse_args()
    d, todas = leer(o.datos)
    antelaciones, prueba = medir(d)
    r = {
        "fecha": datetime.now(UTC).strftime("%Y-%m-%d"),
        "codigo": o.codigo,
        "desde": f"{d.foto.min():%Y-%m-%d}",
        "hasta": f"{d.foto.max():%Y-%m-%d}",
        "prueba_desde": f"{prueba.foto.min():%Y-%m-%d}",
        "cruces": todas,
        "utiles": len(d),
        "aprende": int(d.entrenamiento.sum()),
        "mide": len(prueba),
        "error": pd.read_csv(o.datos / "error.csv").to_dict("records"),
        "antelaciones": antelaciones,
    }
    o.salida.mkdir(parents=True, exist_ok=True)
    (o.salida / "resultado.json").write_text(json.dumps(r, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    texto = informe(r)
    (o.salida / "informe.md").write_text(texto, encoding="utf-8")
    print(texto)


if __name__ == "__main__":
    principal()
