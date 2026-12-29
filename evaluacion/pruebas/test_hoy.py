import tempfile
import unittest
from pathlib import Path

import numpy as np
import pandas as pd

from serviola_evaluacion import hoy


def cerca_de_verdad(altura, lado):
    """La probabilidad exacta de acabar a menos de un kilómetro con los errores de «cruces», por sorteo."""
    z = np.random.default_rng(5).normal(size=(4000, 2))
    return ((altura[:, None] + 0.2 * z[:, 0]) ** 2 + (lado[:, None] + 0.8 * z[:, 1]) ** 2 < 1).mean(1)


def cruces(n=3000):
    azar = np.random.default_rng(3)
    foto = pd.Timestamp("2026-08-01", tz="UTC") + pd.to_timedelta(np.sort(azar.integers(0, 100, n)), "D")
    altura, lado = azar.normal(0, 1, n), azar.normal(0, 2, n)
    final_altura, final_lado = altura + azar.normal(0, 0.2, n), lado + azar.normal(0, 0.8, n)
    return pd.DataFrame({
        "foto": foto.strftime("%Y-%m-%dT%H:%M:%SZ"), "entrenamiento": foto < "2026-10-10", "antelacion": azar.choice([1, 3], n), "dias": 1.5,
        "principal": azar.integers(1, 40, n), "otro": azar.integers(100, 900, n), "starlink": azar.random(n) < 0.4,
        "distancia": np.hypot(altura, lado), "altura": altura, "lado": lado, "cxx": 0.64, "cxy": 0.0, "cyy": 0.04, "velocidad": 10.0,
        "edad": 2.0, "edad_otro": 2.0, "radio": 5.0, "probabilidad": 1e-6 * np.exp(-altura**2), "peor_caso": 1e-5 * np.exp(-altura**2),
        "fisico": cerca_de_verdad(altura, lado), "final": np.hypot(final_altura, final_lado), "final_altura": final_altura, "dias_final": 0.4, "datos_nuevos": azar.random(n) < 0.9,
    })  # fmt: skip


class Hoy(unittest.TestCase):
    def test_lo_que_se_mide_es_posterior_a_lo_que_se_aprende(self):
        with tempfile.TemporaryDirectory() as t:
            carpeta = Path(t)
            cruces().to_csv(carpeta / "cruces.csv", index=False)
            d, todas = hoy.leer(carpeta)
        self.assertEqual(todas, 3000)
        self.assertTrue(d.datos_nuevos.all())
        self.assertGreaterEqual(d.foto[d.prueba].min() - d.foto[d.entrenamiento].max(), pd.Timedelta(days=hoy.SEPARACION_DIAS))
        resultado, prueba = hoy.medir(d)
        self.assertEqual(set(resultado), {1, 3})
        self.assertEqual(sum(a["cruces"] for a in resultado.values()), len(prueba))
        # Con el error bien puesto, el modelo físico acierta con sus probabilidades.
        self.assertAlmostEqual(prueba.fisico.mean(), prueba.cerca.mean(), delta=0.04)


if __name__ == "__main__":
    unittest.main()
