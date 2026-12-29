"""Pasa el resultado a un informe legible. No calcula nada: todas las cifras salen de `resultado.json`."""


def _n(valor, decimales=3):
    entero, _, resto = f"{valor:,.{decimales}f}".partition(".")
    return entero.replace(",", ".") + ("," + resto if resto else "")


def _ic(par, decimales=3):
    return f"de {_n(par[0], decimales)} a {_n(par[1], decimales)}"


def _pc(valor, decimales=1):
    return _n(100 * valor, decimales) + " %"


def _tabla(cabecera, filas):
    return "\n".join(["| " + " | ".join(cabecera) + " |", "|---|" + "---:|" * (len(cabecera) - 1), *("| " + " | ".join(f) + " |" for f in filas)])


def _modelos(modelos):
    comparacion = _tabla(
        ["Modelo", "Precisión media", "Margen del 95 %", "Mejora sobre la línea base", "Margen del 95 %"],
        [
            [m["modelo"], _n(m["precision_media"]), _ic(m["precision_media_ic"])]
            + ([_n(m["mejora"]), _ic(m["mejora_ic"])] if "mejora" in m else ["", ""])
            for m in modelos
        ],
    )
    reto = _tabla(
        ["Modelo", "Puntuación (menos es mejor)", "Error", "F2", "Graves detectados", "Señalados"],
        [
            [
                m["modelo"],
                _n(m["reto"]["puntuacion"]),
                _n(m["reto"]["error"]),
                _n(m["reto"]["f2"]),
                f"{m['reto']['graves_detectados']} de {m['reto']['graves']}",
                _n(m["reto"]["senalados"], 0),
            ]
            for m in modelos
        ],
    )
    return f"{comparacion}\n\nCon la puntuación del reto de la ESA:\n\n{reto}"


def _veredicto(modelos):
    mejores = [m["modelo"] for m in modelos if "mejora" in m and m["mejora_ic"][0] > 0]
    if mejores:
        return f"**Mejora demostrada:** {' y '.join(mejores)}."
    return "**Ninguno demuestra una mejora:** el margen incluye el cero. La línea base se queda."


def _intervalos(cobertura):
    if all(0.87 <= c["dentro"] <= 0.93 for c in cobertura):
        return "Entran en lo admitido de antemano, entre el 87 % y el 93 %."
    return "**No valen:** antes de medir se fijó que debían acertar entre el 87 % y el 93 %. No se enseñan en ningún otro sitio."


def escribir(r):
    d = r["datos"]
    partes = [
        "# Evaluación con los avisos reales de la ESA",
        f"Ejecutada el {r['fecha']} con el código `{r['codigo'][:7]}`. Se repite con `python -m serviola_evaluacion`, en `evaluacion/`.",
        "La pregunta: con lo que se sabe **dos días antes** del cruce, ¿se puede saber si el último aviso será grave (más de 1 entre un millón)?",
        f"- {_n(d['avisos'], 0)} avisos de {_n(d['eventos'], 0)} eventos. Se pueden evaluar {_n(d['evaluables'], 0)}: los que tienen un aviso dos días "
        f"antes y otro en el último día.\n- Solo **{d['graves']}** acabaron siendo graves.\n- Validación cruzada en cinco partes, por grupos de la misma "
        f"misión con un objeto en una órbita casi igual ({_n(d['grupos'], 0)} grupos). Cada predicción es de un modelo que no había visto ese grupo.",
        "## ¿Se predice mejor que repitiendo el último aviso?",
        _veredicto(r["modelos"]),
        _modelos(r["modelos"]),
    ]
    if "oficial" in r:
        o = r["oficial"]
        partes += [
            "## La prueba oficial",
            f"{_n(o['eventos'], 0)} de sus {_n(o['de'], 0)} eventos tienen todos los datos; {o['graves']} son graves. La proporción de casos graves es mucho mayor que en el "
            "entrenamiento, así que sus cifras no se pueden comparar con las de arriba. Una exploración anterior ya la había mirado, y esta es la segunda "
            "y última vez.",
            _veredicto(o["modelos"]),
            _modelos(o["modelos"]),
        ]
    partes += [
        "## ¿Son de fiar las probabilidades?",
        *(
            f"{nombre}:\n\n"
            + _tabla(
                ["Probabilidad prevista", "Eventos", "Media prevista", "Ocurrió"],
                [[f"{_n(100 * t['desde'], 1)} a {_pc(t['hasta'])}", _n(t["eventos"], 0), _pc(t["previsto"], 2), _pc(t["real"], 2)] for t in tramos],
            )
            for nombre, tramos in r["calibracion"].items()
        ),
        "Los intervalos del 90 % del modelo físico, sobre el riesgo final:",
        _tabla(
            ["Eventos", "Cuántos", "Dentro del intervalo", "Anchura típica (en factores de diez)"],
            [[c["grupo"], _n(c["eventos"], 0), _pc(c["dentro"]), _n(c["anchura"], 1)] for c in r["cobertura"]],
        ),
        _intervalos(r["cobertura"]),
        "## ¿Cuánto trabajo se ahorra?",
        "Qué parte de las alertas hay que revisar para no perder más que una de cada diez graves, o una de cada veinte:",
        _tabla(
            ["Modelo", "Conservando el 90 %", "Conservando el 95 %"],
            [[m["modelo"], *(f"{_pc(t['revisar'])} ({t['conservadas']} de {t['graves']})" for t in m["trabajo"])] for m in r["modelos"]],
        ),
        "Dos formas de decidir. La fija revisa lo que hoy es grave. La otra revisa si la probabilidad del modelo físico compensa el coste de "
        "equivocarse. El gasto se cuenta en revisiones por cada mil alertas.",
        _tabla(
            ["Perder una grave cuesta como", "Fija: gasto", "Fija: perdidas", "Por costes: gasto", "Por costes: perdidas", "Ahorro, margen del 95 %"],
            [
                [
                    f"{_n(f['coste'], 0)} revisiones",
                    _n(f["opciones"][0]["gasto"], 1),
                    str(f["opciones"][0]["perdidas"]),
                    _n(f["opciones"][1]["gasto"], 1),
                    str(f["opciones"][1]["perdidas"]),
                    _ic(f["ahorro_ic"], 1),
                ]
                for f in r["decision"]
            ],
        ),
        "## ¿Coincide nuestra probabilidad con la de la ESA?",
        "Recalculada desde la posición, la velocidad y el error que trae cada aviso, con la mitad del tamaño como radio:",
        _tabla(
            ["Fórmula", "Avisos", "Cuántos", "A menos de un 12 %", "A menos del doble"],
            [[g["formula"], g["grupo"], _n(g["avisos"], 0), _pc(g["a_005"]), _pc(g["a_03"])] for g in r["recalculo"]["formulas"]],
        ),
        "El mínimo fijado antes de medir era el 90 % de los graves a menos de un 12 %. La primera vez se midió con la fórmula corta y no llegaba. La causa es que "
        "supone objetos pequeños frente al error, y algunos no lo son. La bandeja usa la exacta. Los modelos de este informe usan la corta, corregida con "
        f"la diferencia de cada aviso. De los graves que siguen lejos, el {_pc(r['recalculo']['lejos_por_tamano'], 0)} se desvía lo mismo en todos los avisos del mismo "
        "evento: apunta a que la ESA usó un tamaño distinto del que publicó.",
        "## ¿Compensa esperar?",
        f"Con la línea base, sobre los {_n(r['esperar'][0]['eventos'], 0)} eventos que tenían aviso en los cuatro momentos, y conservando nueve de cada diez graves:",
        _tabla(
            ["Se decide", "Hay que revisar", "Graves conservadas"],
            [[f"{e['dias']:.0f} días antes", _pc(e["revisar"]), f"{e['conservadas']} de {e['graves']}"] for e in r["esperar"]],
        ),
        "## Límites",
        "- «Acabar en grave» es lo que decía el último aviso, no un choque.\n- Los avisos son de 2015 a 2019, antes de las grandes constelaciones.\n"
        "- No llevan fecha, así que no se puede comprobar si un modelo ajustado con el pasado sirve para el futuro.\n"
        "- Estas cifras no valen para la bandeja diaria, que usa datos públicos mucho peores.",
        "Datos: [ESA, Collision Avoidance Challenge](https://zenodo.org/records/4463683), CC BY 4.0. Línea base y puntuación: "
        "[Uriot y otros](https://arxiv.org/abs/2008.03069).",
    ]
    return "\n\n".join(partes) + "\n"
