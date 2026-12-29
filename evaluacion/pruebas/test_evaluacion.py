import unittest

import numpy as np
import pandas as pd

from serviola_evaluacion import datos, geometria, metricas, modelos
from serviola_evaluacion.__main__ import recalcular

AZAR = np.random.default_rng(1)


def avisos(eventos=120, por_evento=4):
    """Avisos inventados con las columnas de verdad. Los errores encogen al acercarse el cruce."""
    filas = []
    for e in range(eventos):
        r, t, n = AZAR.normal(0, [150, 900, 500])
        for i in range(por_evento):
            s = 1.6 ** (por_evento - i)
            fila = {
                "event_id": e, "mission_id": e % 5, "time_to_tca": [5.2, 3.1, 2.2, 0.4][i], "c_object_type": "DEBRIS",
                "t_j2k_sma": 7000.0, "t_span": 6.0, "c_span": 4.0,
                "relative_position_r": r + AZAR.normal(0, 10 * s), "relative_position_t": t, "relative_position_n": n,
                "relative_velocity_r": 10.0, "relative_velocity_t": -9000.0, "relative_velocity_n": 9000.0,
                "max_risk_estimate": -5.0, "max_risk_scaling": 2.0, "miss_distance": np.hypot(r, np.hypot(t, n)), "relative_speed": 12700.0,
                "mahalanobis_distance": 3.0, "c_obs_used": 30, "c_j2k_sma": 7001.0 + 40 * (e // 2), "c_j2k_inc": 98.0, "c_j2k_ecc": 0.001,
            }
            for o in "tc":
                fila |= {f"{o}_sigma_r": 20.0 * s, f"{o}_sigma_t": 150.0 * s, f"{o}_sigma_n": 20.0 * s, f"{o}_ct_r": -0.1, f"{o}_cn_r": 0.0, f"{o}_cn_t": 0.0}
            filas.append(fila)
    d = pd.DataFrame(filas)
    m, c = geometria.plano(d)
    s, rho = geometria.sigmas(c)
    d["risk"] = np.maximum(geometria.log_probabilidad(m, s, rho, np.full(len(d), 5.0)), -30)
    return d


class Geometria(unittest.TestCase):
    def test_separacion_y_error_en_el_plano(self):
        d = avisos(3)
        m, c = geometria.plano(d)
        v = d[[f"relative_velocity_{e}" for e in "rtn"]].to_numpy()
        r = d[[f"relative_position_{e}" for e in "rtn"]].to_numpy()
        fuera = np.linalg.norm(np.cross(r, v), axis=1) / np.linalg.norm(v, axis=1)
        np.testing.assert_allclose(np.linalg.norm(m, axis=1), fuera)
        self.assertTrue((np.linalg.det(c) > 0).all())
        # La velocidad es casi horizontal: el segundo eje es la altura.
        np.testing.assert_allclose(m[:, 1], d.relative_position_r, atol=3)

    def test_la_formula_corta_coincide_con_la_integral(self):
        m, s, rho, radio = np.array([80.0, -40.0]), np.array([120.0, 60.0]), 0.4, 5.0
        c = np.array([[s[0] ** 2, rho * s[0] * s[1]], [rho * s[0] * s[1], s[1] ** 2]])
        x, y = np.meshgrid(*[np.linspace(-radio, radio, 401)] * 2)
        dentro = x**2 + y**2 <= radio**2
        d = np.stack([x[dentro], y[dentro]], 1) - m
        densidad = np.exp(-0.5 * np.einsum("ni,ij,nj->n", d, np.linalg.inv(c), d)) / (2 * np.pi * np.sqrt(np.linalg.det(c)))
        integral = densidad.sum() * (2 * radio / 400) ** 2
        self.assertAlmostEqual(geometria.log_probabilidad(m, s, rho, radio), np.log10(integral), delta=0.01)

    def test_la_exacta_vale_tambien_con_objetos_grandes(self):
        # Sin error que los separe, dos objetos centrados chocan con probabilidad 1 - exp(-r²/2σ²).
        m, s, rho = np.zeros((2, 2)), np.full((2, 2), 10.0), np.zeros(2)
        radio = np.array([1.0, 20.0])
        exacta = geometria.log_probabilidad_exacta(m, s, rho, radio)
        np.testing.assert_allclose(exacta, np.log10(1 - np.exp(-(radio**2) / 200)), atol=0.01)
        self.assertGreater(geometria.log_probabilidad(m, s, rho, radio)[1] - exacta[1], 0.3)

    def test_el_recalculo_cuenta_las_diferencias(self):
        d = avisos()
        exacta = recalcular(d)["formulas"][0]
        self.assertGreater(exacta["a_005"], 0.99)
        doble = recalcular(d.assign(risk=d.risk + 0.2))["formulas"][0]
        self.assertLess(doble["a_005"], 0.01)
        self.assertGreater(doble["a_03"], 0.99)


class Datos(unittest.TestCase):
    def test_no_se_mira_nada_posterior_al_corte(self):
        d = avisos(10)
        corte = datos.en_corte(d, 2)
        self.assertTrue((corte.time_to_tca == 2.2).all())
        d.loc[d.time_to_tca < 2, "risk"] = 0
        pd.testing.assert_frame_equal(corte, datos.en_corte(d, 2))
        self.assertTrue((datos.finales(d).risk == 0).all())

    def test_los_encuentros_repetidos_van_juntos(self):
        corte = datos.en_corte(avisos(10), 2)
        corte["mission_id"] = 1
        g = datos.grupos(corte)
        self.assertEqual(g[0], g[1])
        self.assertNotEqual(g[1], g[2])


class Modelos(unittest.TestCase):
    def setUp(self):
        d = avisos()
        self.ahora, self.final = datos.en_corte(d, 2), datos.finales(d)

    def test_el_fisico_da_probabilidades_repetibles_y_un_intervalo_ordenado(self):
        m = modelos.Fisico().ajustar(self.ahora, self.final)
        p = m.predecir(self.ahora)
        self.assertTrue(((p >= 0) & (p <= 1.0001)).all())
        np.testing.assert_array_equal(p, m.predecir(self.ahora))
        i = m.intervalo(self.ahora)
        self.assertTrue((i[:, 0] <= i[:, 1]).all())

    def test_ningun_evento_es_vecino_de_si_mismo(self):
        m = modelos.Fisico().ajustar(self.ahora, self.final)
        cerca = m.sortear(self.ahora.iloc[:1])
        # Si se cambia lo que le pasó a ese evento, su propia predicción no se entera.
        otra = modelos.Fisico().ajustar(self.ahora, self.final)
        otra.mueve[otra.eventos == self.ahora.index[0]] = 1e6
        np.testing.assert_array_equal(cerca, otra.sortear(self.ahora.iloc[:1]))

    def test_los_arboles_solo_usan_numeros(self):
        x = modelos.Arboles.variables(self.ahora)
        self.assertEqual(len(x), len(self.ahora))
        self.assertTrue((x.dtypes == float).all())


class Metricas(unittest.TestCase):
    def test_la_puntuacion_del_reto(self):
        real = np.array([-5.0, -4.0, -7.0, -30.0])
        r = metricas.del_reto(real, np.array([-5.0, -7.0, -5.0, -7.0]))
        self.assertEqual((r["graves"], r["graves_detectados"], r["senalados"]), (2, 1, 2))
        self.assertAlmostEqual(r["f2"], 0.5)
        self.assertAlmostEqual(r["error"], 4.5)

    def test_el_umbral_no_parte_empates(self):
        grave = np.array([True, False, True, False])
        self.assertEqual(metricas.umbral_f2(grave, np.array([0.9, 0.5, 0.5, 0.1])), 0.5)

    def test_el_trabajo_cuenta_lo_que_se_conserva(self):
        grave = np.array([True] * 10 + [False] * 90)
        nota = np.r_[np.linspace(1, 0.1, 10), np.zeros(90)]
        r = metricas.trabajo(grave, nota, 0.9)
        self.assertEqual((r["conservadas"], round(r["revisar"], 2)), (9, 0.09))


if __name__ == "__main__":
    unittest.main()
