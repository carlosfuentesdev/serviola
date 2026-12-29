"""El cruce visto de frente, con la incertidumbre que trae cada aviso.

Misma geometría que `PlanoDelCruce` en Java: el eje vertical es la altura y el horizontal va de lado. En metros.
"""

import numpy as np

MU = 3.986004418e14
DIEZ = np.log(10)


def _unitario(v):
    return v / np.linalg.norm(v, axis=1)[:, None]


def _covarianza(d, objeto):
    sigma = d[[f"{objeto}_sigma_{e}" for e in "rtn"]].to_numpy(float)
    r = np.zeros((len(d), 3, 3))
    r[:, range(3), range(3)] = 1
    for i, j, nombre in ((1, 0, "ct_r"), (2, 0, "cn_r"), (2, 1, "cn_t")):
        r[:, i, j] = r[:, j, i] = d[f"{objeto}_{nombre}"]
    return r * sigma[:, :, None] * sigma[:, None, :]


def plano(d):
    """Separación (n, 2) y covarianza conjunta (n, 2, 2) en el plano perpendicular a la velocidad relativa."""
    posicion = d[[f"relative_position_{e}" for e in "rtn"]].to_numpy(float)
    velocidad = d[[f"relative_velocity_{e}" for e in "rtn"]].to_numpy(float)
    semieje = d["t_j2k_sma"].to_numpy(float) * 1e3
    cero = 0 * semieje

    # Los ejes del otro objeto se reconstruyen suponiendo circular la órbita del protegido: el aviso no trae su velocidad.
    velocidad_otro = np.c_[cero, np.sqrt(MU / semieje), cero] + velocidad
    radial = _unitario(np.c_[semieje, cero, cero] + posicion)
    normal = _unitario(np.cross(radial, velocidad_otro))
    giro = np.stack([radial, np.cross(normal, radial), normal], 2)
    conjunta = _covarianza(d, "t") + giro @ _covarianza(d, "c") @ giro.transpose(0, 2, 1)

    avance = _unitario(velocidad)
    lado = _unitario(np.cross(np.tile([1.0, 0, 0], (len(d), 1)), avance))
    arriba = np.cross(avance, lado)
    proyeccion = np.stack([lado, arriba], 1)
    return (proyeccion @ posicion[:, :, None])[:, :, 0], proyeccion @ conjunta @ proyeccion.transpose(0, 2, 1)


def log_probabilidad(m, sigma, rho, radio):
    """Logaritmo decimal de la probabilidad para objetos pequeños frente al error, que es el caso de casi todos los avisos."""
    libre = np.maximum(1 - rho**2, 1e-9)
    x, y = m[..., 0] / sigma[..., 0], m[..., 1] / sigma[..., 1]
    lejania = (x**2 - 2 * rho * x * y + y**2) / libre
    return np.log10(radio**2 / (2 * sigma[..., 0] * sigma[..., 1] * np.sqrt(libre))) - lejania / 2 / DIEZ


def sigmas(covarianza):
    """Los dos errores típicos y su correlación."""
    s = np.sqrt(np.stack([covarianza[:, 0, 0], covarianza[:, 1, 1]], 1))
    return s, np.clip(covarianza[:, 0, 1] / s[:, 0] / s[:, 1], -0.9999, 0.9999)


def log_probabilidad_exacta(m, sigma, rho, radio, pasos=41):
    """La misma probabilidad sumada sobre todo el disco, sin suponer que los objetos son pequeños frente al error."""
    lado = np.linspace(-1, 1, pasos)
    x, y = np.meshgrid(lado, lado)
    dentro = x**2 + y**2 <= 1
    x, y = x[dentro], y[dentro]
    libre = np.maximum(1 - rho**2, 1e-9)[:, None]
    a = (x * radio[:, None] - m[:, [0]]) / sigma[:, [0]]
    b = (y * radio[:, None] - m[:, [1]]) / sigma[:, [1]]
    exponente = -(a**2 - 2 * rho[:, None] * a * b + b**2) / 2 / libre
    mayor = exponente.max(1)
    media = np.exp(exponente - mayor[:, None]).mean(1)
    return np.log10(media * radio**2 / (2 * sigma[:, 0] * sigma[:, 1] * np.sqrt(libre[:, 0]))) + mayor / DIEZ
