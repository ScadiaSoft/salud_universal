"""Bitácora de acciones relevantes (accesos a expedientes, revisiones, altas, etc.)."""
from __future__ import annotations

from typing import Optional

from sqlalchemy.orm import Session

from .modelos import Auditoria

INICIO_SESION = "INICIO_SESION"
VER_EXPEDIENTE = "VER_EXPEDIENTE"
VER_EVALUACION = "VER_EVALUACION"
REVISAR_EVALUACION = "REVISAR_EVALUACION"
REGISTRAR_SEGUIMIENTO = "REGISTRAR_SEGUIMIENTO"
AGENDAR_CITA = "AGENDAR_CITA"
ACTUALIZAR_CITA = "ACTUALIZAR_CITA"
ALTA_MEDICO = "ALTA_MEDICO"
CAMBIAR_ESTADO_MEDICO = "CAMBIAR_ESTADO_MEDICO"
ACTUALIZAR_EXPEDIENTE = "ACTUALIZAR_EXPEDIENTE"
FINALIZAR_EVALUACION = "FINALIZAR_EVALUACION"
REGISTRO_PACIENTE = "REGISTRO_PACIENTE"


def registrar(sesion: Session, usuario_id: Optional[int], accion: str, entidad: str,
              entidad_id: Optional[int] = None, detalle: Optional[str] = None) -> None:
    if detalle and len(detalle) > 300:
        detalle = detalle[:297] + "..."
    sesion.add(Auditoria(usuario_id=usuario_id, accion=accion, entidad=entidad,
                         entidad_id=entidad_id, detalle=detalle))
