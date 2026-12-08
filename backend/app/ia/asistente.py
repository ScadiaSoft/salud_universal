"""Fachada del asistente: usa Claude si hay ANTHROPIC_API_KEY y, si no (o si falla), el motor de reglas."""
from __future__ import annotations

import json
import logging
from datetime import datetime, timezone

from ..config import config
from ..modelos import AutorMensaje, MensajeChat
from . import reglas
from .contexto import ContextoPaciente

log = logging.getLogger(__name__)

URGENCIAS = {"BAJA", "MEDIA", "ALTA", "URGENTE"}

PROMPT_ENTREVISTA = """Eres el asistente de pre-evaluación de la plataforma SALUD UNIVERSAL (México). Tu trabajo es \
entrevistar al paciente para que un médico revise su caso después. Reglas:
- Responde siempre en español, con calidez y en máximo 3 frases.
- Haz UNA sola pregunta por turno. Cubre: motivo, inicio y evolución, intensidad (1-10), síntomas asociados, \
factores que mejoran o empeoran y medicamentos tomados.
- No des diagnósticos, no recetes medicamentos ni dosis.
- Si detectas signos de alarma, indica llamar al 911 o acudir a urgencias de inmediato.
- Cuando tengas suficiente información (normalmente 5 o 6 preguntas), agradece y pide al paciente que pulse \
«Finalizar evaluación» para enviar su caso al médico.
Datos del expediente:
{expediente}"""

PROMPT_EVALUACION = """Eres un asistente clínico que prepara una pre-evaluación para que la revise un médico. A partir del \
expediente y la entrevista, responde ÚNICAMENTE con un objeto JSON válido (sin texto adicional) con estas claves:
"urgencia": una de BAJA | MEDIA | ALTA | URGENTE,
"resumen": resumen clínico breve y objetivo para el médico (máx. 80 palabras),
"sintomas": lista de síntomas referidos,
"posiblesCausas": lista corta de diagnósticos diferenciales a considerar (solo para el médico),
"recomendaciones": recomendaciones generales y seguras para el paciente, sin medicamentos ni dosis,
"signosAlarma": signos que, si aparecen, requieren acudir a urgencias,
"especialidadSugerida": especialidad médica sugerida.
Expediente:
{expediente}"""


def _cliente():
    import anthropic  # importación tardía: solo hace falta si hay clave

    return anthropic.Anthropic(api_key=config.anthropic_api_key, timeout=45)


def _texto(respuesta) -> str:
    texto = "".join(b.text for b in respuesta.content if getattr(b, "type", "") == "text").strip()
    if not texto:
        raise ValueError("La IA no devolvió texto")
    return texto


def saludo(ctx: ContextoPaciente) -> str:
    return (
        f"Hola {ctx.primer_nombre}, soy el asistente de Salud Universal. Te haré algunas preguntas para preparar "
        "tu evaluación, que después revisará un médico. No sustituyo una consulta médica: si tienes una "
        "emergencia, llama al 911. ¿Qué molestia o síntoma te trae hoy?"
    )


def _conversacion(historial: list[MensajeChat]) -> list[dict]:
    """La API exige que la conversación empiece con el usuario y alterne turnos."""
    salida: list[dict] = []
    for m in historial:
        rol = "user" if m.autor == AutorMensaje.PACIENTE else "assistant"
        if not salida and rol == "assistant":
            continue
        if salida and salida[-1]["role"] == rol:
            salida[-1]["content"] += "\n" + m.contenido
        else:
            salida.append({"role": rol, "content": m.contenido})
    return salida


def responder(ctx: ContextoPaciente, historial: list[MensajeChat]) -> str:
    if config.ia_habilitada:
        try:
            r = _cliente().messages.create(
                model=config.ia_modelo, max_tokens=400,
                system=PROMPT_ENTREVISTA.format(expediente=ctx.para_prompt()),
                messages=_conversacion(historial),
            )
            return _texto(r)
        except Exception as ex:  # noqa: BLE001 — cualquier fallo cae al motor de reglas
            log.warning("Falló la IA en la entrevista; se usa el motor de reglas: %s", ex)
    return reglas.responder([m.contenido for m in historial if m.autor == AutorMensaje.PACIENTE])


def evaluar(ctx: ContextoPaciente, historial: list[MensajeChat], alarma: bool) -> dict:
    resultado: dict | None = None
    motor = "reglas"
    if config.ia_habilitada:
        try:
            transcripcion = "\n".join(
                ("Paciente: " if m.autor == AutorMensaje.PACIENTE else "Asistente: ") + m.contenido for m in historial
            )
            r = _cliente().messages.create(
                model=config.ia_modelo, max_tokens=1200,
                system=PROMPT_EVALUACION.format(expediente=ctx.para_prompt()),
                messages=[{"role": "user", "content": "Entrevista:\n" + transcripcion}],
            )
            texto = _texto(r)
            resultado = json.loads(texto[texto.index("{"): texto.rindex("}") + 1])
            motor = "claude"
        except Exception as ex:  # noqa: BLE001
            log.warning("Falló la IA en la evaluación; se usa el motor de reglas: %s", ex)
    if resultado is None:
        respuestas = [m.contenido for m in historial if m.autor == AutorMensaje.PACIENTE]
        resultado = reglas.evaluar(ctx, respuestas, alarma)

    urgencia = str(resultado.get("urgencia") or "").strip().upper()
    if urgencia not in URGENCIAS:
        urgencia = "MEDIA"
    if alarma:
        urgencia = "URGENTE"
    resultado["urgencia"] = urgencia
    resultado["motor"] = motor
    resultado["generadoEn"] = datetime.now(timezone.utc).isoformat()
    return resultado
