"""Tres formas de predecir, dos días antes, cómo acabará el riesgo.

Todas tienen la misma forma: `ajustar(ahora, final)` y `predecir(ahora)`, que devuelve la probabilidad de acabar en riesgo alto.
"""

import lightgbm as lgb
import numpy as np
import pandas as pd

from . import geometria
from .datos import ALTO, SITUACION

SUELO = -12.0
"""Por debajo de 1 entre un billón, las diferencias no significan nada."""


class LineaBase:
    """El riesgo final será el del último aviso."""

    nombre = "Línea base"

    def ajustar(self, ahora, final):
        return self

    def predecir(self, ahora):
        return ahora.risk.clip(lower=SUELO).to_numpy()


class Fisico:
    """Sortea futuros posibles: cuánto se moverá la distancia prevista y cuánto encogerá el error.

    No aprende de los pocos casos graves. De eventos parecidos del entrenamiento toma dos cosas: cuánto encogió el error y cuánto se movió
    el cruce, medido en errores. Así recoge que unos pocos cambian mucho más de lo que el aviso anuncia.
    """

    nombre = "Modelo físico"
    VECINOS = 400
    SORTEOS = 500

    def __init__(self, semilla=0):
        self.semilla = semilla

    def ajustar(self, ahora, final):
        completos = final.dropna(subset=["relative_position_r", "c_sigma_t", "c_ct_r", "c_cn_t", "t_ct_r", "c_span"])
        ahora = ahora.loc[completos.index]
        m0, c0 = geometria.plano(ahora)
        m1, c1 = geometria.plano(completos)
        (s0, _), (s1, _) = geometria.sigmas(c0), geometria.sigmas(c1)
        bien = np.isfinite(s1).all(1) & (s1 > 0).all(1)
        orden = np.argsort(s0[bien, 0])
        self.eventos = ahora.index.to_numpy()[bien][orden]
        self.tamano = np.log(s0[bien, 0])[orden]
        self.encoge = (s1 / s0)[bien][orden]
        self.mueve = ((m1 - m0) / s0)[bien][orden]
        return self

    def sortear(self, ahora):
        """Riesgos finales posibles, en logaritmo: una fila por evento."""
        azar = np.random.default_rng(self.semilla)
        m, c = geometria.plano(ahora)
        s, rho = geometria.sigmas(c)
        radio = ((ahora.t_span + ahora.c_span) / 2).to_numpy()
        # La fórmula corta y la cifra del aviso difieren un poco: se corrige con la diferencia de hoy.
        # El -30 de la ESA significa «despreciable» y no sirve para corregir nada.
        hoy = ahora.risk.to_numpy()
        ajuste = np.where(hoy > -29, np.clip(hoy - geometria.log_probabilidad(m, s, rho, radio), -1, 1), 0)

        n = len(self.tamano)
        ancho = min(self.VECINOS, n - 1)
        primero = np.clip(np.searchsorted(self.tamano, np.log(s[:, 0])) - ancho // 2, 0, n - ancho)
        k = primero[:, None] + azar.integers(0, ancho, (len(m), self.SORTEOS))
        # Un evento del propio entrenamiento no puede hacer de vecino de sí mismo.
        k = np.where(self.eventos[k] == ahora.index.to_numpy()[:, None], np.where(k + 1 < n, k + 1, k - 1), k)
        signo = azar.choice([-1.0, 1.0], (len(m), self.SORTEOS, 2))
        futura = m[:, None, :] + self.mueve[k] * signo * s[:, None, :]
        riesgo = geometria.log_probabilidad(futura, self.encoge[k] * s[:, None, :], rho[:, None], radio[:, None])
        return np.maximum(riesgo + ajuste[:, None], SUELO)

    def predecir(self, ahora):
        # Con los empates en cero decide el riesgo de hoy.
        return (self.sortear(ahora) >= ALTO).mean(1) + 1e-6 * (ahora.risk.clip(lower=SUELO).to_numpy() - SUELO)

    def intervalo(self, ahora, cobertura=0.9):
        cola = 50 * (1 - cobertura)
        return np.percentile(self.sortear(ahora), [cola, 100 - cola], axis=1).T


class Arboles:
    """LightGBM con lo que dice el último aviso y cómo venía cambiando."""

    nombre = "LightGBM"
    PARAMETROS = {
        "objective": "binary",
        "learning_rate": 0.03,
        "num_leaves": 15,
        "min_child_samples": 40,
        "subsample": 0.8,
        "subsample_freq": 1,
        "colsample_bytree": 0.7,
        "reg_lambda": 5.0,
        "n_estimators": 300,
        "verbosity": -1,
        "deterministic": True,
        "force_row_wise": True,
        "seed": 0,
    }

    @staticmethod
    def variables(ahora):
        m, c = geometria.plano(ahora)
        s, rho = geometria.sigmas(c)
        x = ahora[[*SITUACION, "risk", "time_to_tca", "avisos", "cambio_riesgo", "riesgo_maximo_visto"]].copy()
        x["riesgo_por_formula"] = np.maximum(geometria.log_probabilidad(m, s, rho, ((ahora.t_span + ahora.c_span) / 2).to_numpy()), -30)
        x["de_lado"], x["en_altura"] = np.abs(m[:, 0]), np.abs(m[:, 1])
        x["error_de_lado"], x["error_en_altura"] = s[:, 0], s[:, 1]
        x["es_resto"] = ahora.c_object_type.eq("DEBRIS")
        return x.astype(float)

    def ajustar(self, ahora, final):
        self.modelo = lgb.LGBMClassifier(**self.PARAMETROS)
        self.modelo.fit(self.variables(ahora), (final.risk >= ALTO).astype(int))
        return self

    def predecir(self, ahora):
        return self.modelo.predict_proba(self.variables(ahora))[:, 1]


def todos():
    return [LineaBase(), Fisico(), Arboles()]


def como_riesgo(alto: np.ndarray, ahora: pd.DataFrame) -> np.ndarray:
    """Convierte «acabará alto o no» en una cifra de riesgo, que es lo que puntúa el reto."""
    return np.where(alto, np.clip(ahora.risk, ALTO + 0.5, None), ALTO - 0.001)
