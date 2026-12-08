"""Detección determinista de signos de alarma en lo que escribe el paciente.

Se ejecuta SIEMPRE antes del modelo de IA: una emergencia nunca depende de la respuesta del modelo.
"""
from __future__ import annotations

import unicodedata
from dataclasses import dataclass
from typing import Optional

RIESGO_VIDA = (
    "suicid", "quitarme la vida", "matarme", "no quiero vivir", "hacerme dano", "lastimarme",
    "acabar con todo", "sobredosis", "desaparecer para siempre",
)

EMERGENCIA = (
    "dolor de pecho", "dolor en el pecho", "opresion en el pecho", "presion en el pecho",
    "no puedo respirar", "dificultad para respirar", "me falta el aire", "me ahogo",
    "desmay", "perdi el conocimiento", "inconsciente", "convulsi",
    "sangrado abundante", "mucha sangre", "vomito con sangre", "vomitando sangre", "heces negras",
    "no puedo mover", "cara chueca", "cara caida", "no puedo hablar", "paralisis", "se me durmio medio cuerpo",
    "envenen", "reaccion alergica grave", "se me cierra la garganta", "labios morados",
    "peor dolor de cabeza de mi vida", "rigidez de cuello",
)

MENSAJE_RIESGO_VIDA = (
    "Gracias por decírmelo; lo que sientes es importante y no tienes que enfrentarlo solo/a. "
    "Si estás en peligro inmediato, llama al 911. También puedes llamar gratis y en cualquier momento "
    "a la Línea de la Vida: 800 911 2000. He marcado tu evaluación como prioritaria para que un médico "
    "la revise lo antes posible. ¿Hay alguien de confianza cerca de ti que pueda acompañarte ahora?"
)

MENSAJE_EMERGENCIA = (
    "Lo que describes puede ser una emergencia. Llama al 911 o acude de inmediato al servicio de "
    "urgencias más cercano; no esperes la respuesta de este asistente. He marcado tu evaluación como "
    "URGENTE para que un médico la revise en cuanto sea posible."
)


@dataclass(frozen=True)
class Alarma:
    tipo: str  # "RIESGO_VIDA" | "EMERGENCIA_MEDICA"
    mensaje: str


def normalizar(texto: Optional[str]) -> str:
    """Minúsculas y sin acentos: 'Opresión' -> 'opresion'."""
    if not texto:
        return ""
    descompuesto = unicodedata.normalize("NFD", texto.lower())
    return "".join(c for c in descompuesto if unicodedata.category(c) != "Mn")


def detectar(texto: str) -> Optional[Alarma]:
    t = normalizar(texto)
    if any(frase in t for frase in RIESGO_VIDA):
        return Alarma("RIESGO_VIDA", MENSAJE_RIESGO_VIDA)
    if any(frase in t for frase in EMERGENCIA):
        return Alarma("EMERGENCIA_MEDICA", MENSAJE_EMERGENCIA)
    return None
