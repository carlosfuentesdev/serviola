"""Descarga los avisos de la ESA, comprueba que son los de siempre y los deja listos para predecir."""

import hashlib
import urllib.request
import zipfile
from pathlib import Path

import numpy as np
import pandas as pd

URL = "https://zenodo.org/records/4463683/files/Collision%20Avoidance%20Challenge%20-%20Dataset.zip"
SHA256 = "df1500146705305006ea506eeccc97f5c2e9593928d6650c503c4f5b5529d0bb"

ALTO = -6.0
"""Riesgo desde el que el reto de la ESA cuenta un aviso como grave: 1 entre un millón."""

CORTE_DIAS = 2.0
"""Solo se usa lo que se sabía dos días antes del cruce, como en el reto."""

EJES = "rtn"
GEOMETRIA = (
    ["t_j2k_sma", "t_span", "c_span"]
    + [f"relative_{k}_{e}" for k in ("position", "velocity") for e in EJES]
    + [f"{o}_{x}" for o in "tc" for x in ("sigma_r", "sigma_t", "sigma_n", "ct_r", "cn_r", "cn_t")]
)
SITUACION = [
    "max_risk_estimate",
    "max_risk_scaling",
    "miss_distance",
    "relative_speed",
    "mahalanobis_distance",
    "c_obs_used",
    "c_j2k_sma",
    "c_j2k_inc",
    "c_j2k_ecc",
]
COLUMNAS = ["event_id", "mission_id", "time_to_tca", "risk", "c_object_type"] + SITUACION + GEOMETRIA


def descargar(carpeta: Path) -> Path:
    """Devuelve la carpeta con los CSV. Si el fichero no es exactamente el esperado, se detiene."""
    carpeta.mkdir(parents=True, exist_ok=True)
    zip_ = carpeta / "esa.zip"
    if not zip_.exists():
        parcial = zip_.with_suffix(".parcial")
        peticion = urllib.request.Request(URL, headers={"User-Agent": "conjunction-research/0.1"})
        with urllib.request.urlopen(peticion, timeout=120) as origen, parcial.open("wb") as destino:
            while trozo := origen.read(1 << 20):
                destino.write(trozo)
        parcial.rename(zip_)
    with zip_.open("rb") as f:
        huella = hashlib.file_digest(f, "sha256").hexdigest()
    if huella != SHA256:
        raise ValueError(f"El fichero de la ESA ha cambiado: {huella}")
    csv = carpeta / "csv"
    if not csv.exists():
        csv.mkdir()
        with zipfile.ZipFile(zip_) as z:
            for nombre in z.namelist():
                if "/kelvins_competition_data/" not in nombre:
                    continue
                if nombre.endswith(".csv"):
                    (csv / Path(nombre).name).write_bytes(z.read(nombre))
                elif nombre.endswith("/train_data.zip"):
                    # El entrenamiento viene en un ZIP dentro del ZIP.
                    with z.open(nombre) as dentro, zipfile.ZipFile(dentro) as otro:
                        (csv / "train_data.csv").write_bytes(otro.read("train_data.csv"))
    return csv


def leer(csv: Path, nombre: str) -> pd.DataFrame:
    return pd.read_csv(csv / f"{nombre}.csv", usecols=lambda c: c in {*COLUMNAS, "true_risk"}).rename(columns={"true_risk": "risk"})


def en_corte(avisos: pd.DataFrame, dias: float) -> pd.DataFrame:
    """El último aviso completo de cada evento con al menos esa antelación, y cómo venía cambiando."""
    antes = avisos[avisos.time_to_tca >= dias].dropna(subset=GEOMETRIA + ["risk"]).sort_values(["event_id", "time_to_tca"])
    por_evento = antes.groupby("event_id")
    ultimo = por_evento.nth(0).set_index("event_id")
    anterior = por_evento.nth(1).set_index("event_id")
    ultimo["avisos"] = por_evento.size()
    ultimo["cambio_riesgo"] = ultimo.risk - anterior.risk.reindex(ultimo.index)
    ultimo["riesgo_maximo_visto"] = por_evento.risk.max()
    return ultimo


def finales(avisos: pd.DataFrame) -> pd.DataFrame:
    """El último aviso de cada evento, si llegó en el último día: es lo que se intenta predecir."""
    ultimo = avisos.sort_values(["event_id", "time_to_tca"]).groupby("event_id").nth(0).set_index("event_id")
    return ultimo[ultimo.time_to_tca < 1]


def grupos(eventos: pd.DataFrame) -> np.ndarray:
    """La misma misión con un objeto en una órbita casi igual es, probablemente, el mismo encuentro repetido."""
    clave = (
        eventos.mission_id.astype(str)
        + "|"
        + (eventos.c_j2k_sma / 10).round().astype(str)
        + "|"
        + eventos.c_j2k_inc.round(1).astype(str)
        + "|"
        + eventos.c_j2k_ecc.round(3).astype(str)
    )
    return pd.factorize(clave)[0]
