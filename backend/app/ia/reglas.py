"""Motor local sin IA generativa: entrevista guiada y clasificación por palabras clave.

Se usa cuando no hay clave de API configurada o si el servicio de IA falla.
"""
from __future__ import annotations

import re
from typing import Optional

from .alarmas import normalizar
from .contexto import ContextoPaciente

PREGUNTAS = [
    "Gracias. ¿Desde cuándo tienes estas molestias? ¿Empezaron de golpe o poco a poco?",
    "Del 1 al 10, ¿qué tan intensa es la molestia ahora? (1 = muy leve, 10 = la peor que has sentido)",
    "¿Has notado otros síntomas, como fiebre, náuseas, vómito, mareo, tos o cambios al orinar?",
    "¿Has tomado algún medicamento o remedio para esto? ¿Te ayudó?",
]

CIERRE = (
    "Gracias, con esto tengo la información necesaria. Cuando quieras, pulsa «Finalizar evaluación» "
    "y un médico revisará tu caso. Si los síntomas empeoran, acude a urgencias."
)

SINTOMAS = {
    "fiebre": "Fiebre", "calentura": "Fiebre", "tos": "Tos", "cabeza": "Cefalea", "migrana": "Cefalea",
    "estomago": "Dolor abdominal", "abdominal": "Dolor abdominal", "panza": "Dolor abdominal",
    "nausea": "Náuseas", "vomit": "Vómito", "diarrea": "Diarrea", "mareo": "Mareo", "garganta": "Dolor de garganta",
    "mocos": "Congestión nasal", "congestion": "Congestión nasal", "ronchas": "Lesiones en piel",
    "comezon": "Prurito", "sarpullido": "Lesiones en piel", "espalda": "Dolor de espalda",
    "rodilla": "Dolor articular", "cansancio": "Fatiga", "ardor al orinar": "Disuria", "ansiedad": "Ansiedad",
    "no puedo dormir": "Insomnio",
}

ESPECIALIDAD = {
    "piel": "Dermatología", "ronchas": "Dermatología", "sarpullido": "Dermatología",
    "ansiedad": "Psicología / Psiquiatría", "triste": "Psicología / Psiquiatría", "orinar": "Urología",
    "embaraz": "Ginecología y obstetricia", "menstrua": "Ginecología y obstetricia",
    "rodilla": "Traumatología y ortopedia", "fractura": "Traumatología y ortopedia",
    "ojo": "Oftalmología", "oido": "Otorrinolaringología",
}


def responder(respuestas_paciente: list[str]) -> str:
    n = len(respuestas_paciente)
    return PREGUNTAS[n - 1] if 1 <= n <= len(PREGUNTAS) else CIERRE


def _numero(texto: str) -> Optional[int]:
    m = re.search(r"\b(10|[1-9])\b", texto)
    return int(m.group(1)) if m else None


def evaluar(ctx: ContextoPaciente, respuestas: list[str], alarma: bool) -> dict:
    todo = normalizar(" ".join(respuestas))
    intensidad = _numero(respuestas[2]) if len(respuestas) >= 3 else None

    sintomas: list[str] = []
    for clave, nombre in SINTOMAS.items():
        if clave in todo and nombre not in sintomas:
            sintomas.append(nombre)

    if alarma:
        urgencia = "URGENTE"
    elif (intensidad is not None and intensidad >= 8) or "sangre" in todo or "fiebre alta" in todo:
        urgencia = "ALTA"
    elif (intensidad is not None and intensidad >= 5) or {"Fiebre", "Vómito", "Diarrea"} & set(sintomas):
        urgencia = "MEDIA"
    else:
        urgencia = "BAJA"

    especialidad = next((v for k, v in ESPECIALIDAD.items() if k in todo), "Medicina general")

    partes = [f"{ctx.descripcion()}.", f"Motivo: {respuestas[0] if respuestas else 'no especificado'}."]
    if len(respuestas) >= 2:
        partes.append(f"Evolución: {respuestas[1]}.")
    if intensidad is not None:
        partes.append(f"Intensidad referida: {intensidad}/10.")
    if len(respuestas) >= 4:
        partes.append(f"Otros síntomas: {respuestas[3]}.")
    if len(respuestas) >= 5:
        partes.append(f"Medicación tomada: {respuestas[4]}.")

    recomendaciones = [
        "Mantente hidratado y descansa.",
        "Evita automedicarte; consulta con tu médico antes de tomar medicamentos nuevos.",
        "Si los síntomas empeoran o aparecen signos de alarma, acude a urgencias o llama al 911.",
    ]
    if alarma:
        recomendaciones.insert(0, "Busca atención de urgencias de inmediato.")

    return {
        "urgencia": urgencia,
        "resumen": " ".join(partes),
        "sintomas": sintomas,
        "posiblesCausas": ["Clasificación automática por reglas: requiere valoración médica para orientar el diagnóstico."],
        "recomendaciones": recomendaciones,
        "signosAlarma": ["Dificultad para respirar", "Dolor en el pecho", "Fiebre mayor a 39 °C que no cede",
                         "Confusión o desmayo", "Sangrado abundante"],
        "especialidadSugerida": especialidad,
    }
