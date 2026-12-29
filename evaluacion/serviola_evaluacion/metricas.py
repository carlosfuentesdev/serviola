"""Cómo se mide, siempre con su margen de error."""

import numpy as np
from sklearn.metrics import average_precision_score

from .datos import ALTO


def del_reto(real, previsto):
    """La puntuación del reto de la ESA: error en los casos graves dividido por F2. Menos es mejor."""
    grave, dicho = real >= ALTO, previsto >= ALTO
    aciertos = (grave & dicho).sum()
    precision = aciertos / max(dicho.sum(), 1)
    cobertura = aciertos / grave.sum()
    f2 = 5 * precision * cobertura / max(4 * precision + cobertura, 1e-12)
    error = np.mean((real - previsto)[grave] ** 2)
    return {
        "puntuacion": float(error / max(f2, 1e-12)),
        "error": float(error),
        "f2": float(f2),
        "graves": int(grave.sum()),
        "graves_detectados": int(aciertos),
        "senalados": int(dicho.sum()),
    }


def precision_media(grave, nota):
    return float(average_precision_score(grave, nota))


def umbral_f2(grave, nota):
    """El corte que más F2 da en el entrenamiento."""
    orden = np.argsort(-nota)
    aciertos = np.cumsum(grave[orden])
    senalados = np.arange(1, len(nota) + 1)
    f2 = 5 * aciertos / (4 * grave.sum() + senalados)
    # Con notas iguales no se puede cortar por en medio.
    cortable = np.r_[nota[orden][1:] < nota[orden][:-1], True]
    return float(nota[orden][np.argmax(np.where(cortable, f2, -1))])


def remuestrear(grupos, funcion, veces=2000, semilla=0):
    """Intervalo del 95 % sorteando grupos enteros, porque dentro de un grupo los eventos se parecen."""
    azar = np.random.default_rng(semilla)
    orden = np.argsort(grupos, kind="stable")
    cortes = np.flatnonzero(np.diff(grupos[orden])) + 1
    trozos = np.split(orden, cortes)
    valores = []
    for _ in range(veces):
        k = np.concatenate([trozos[i] for i in azar.integers(0, len(trozos), len(trozos))])
        valor = funcion(k)
        if valor is not None:
            valores.append(valor)
    return [float(v) for v in np.percentile(valores, [2.5, 97.5])]


def calibracion(grave, probabilidad, bordes=(0, 0.001, 0.01, 0.05, 0.15, 0.3, 1.000001)):
    tramos = []
    for desde, hasta in zip(bordes, bordes[1:]):
        dentro = (probabilidad >= desde) & (probabilidad < hasta)
        if dentro.any():
            tramos.append(
                {
                    "desde": desde,
                    "hasta": min(hasta, 1),
                    "eventos": int(dentro.sum()),
                    "previsto": float(probabilidad[dentro].mean()),
                    "real": float(grave[dentro].mean()),
                }
            )
    return tramos


def trabajo(grave, nota, conservar):
    """Qué parte de las alertas hay que revisar para no perder más que las permitidas."""
    perdibles = int(grave.sum() * (1 - conservar) + 1e-9)
    corte = np.sort(nota[grave])[perdibles]
    revisadas = nota >= corte
    return {"conservar": conservar, "graves": int(grave.sum()), "conservadas": int((revisadas & grave).sum()), "revisar": float(revisadas.mean())}
