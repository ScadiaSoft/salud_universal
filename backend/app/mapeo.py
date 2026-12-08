"""Conversión de tablas a los datos que devuelve la API."""
from __future__ import annotations

from datetime import date
from typing import Optional

from sqlalchemy import select
from sqlalchemy.orm import Session

from .config import config
from .db import ahora
from .ia.contexto import ContextoPaciente
from .modelos import Cita, Evaluacion, Medico, MensajeChat, Paciente, RevisionMedica, Seguimiento
from . import esquemas as e


def edad(nacimiento: Optional[date]) -> Optional[int]:
    if nacimiento is None:
        return None
    hoy = ahora().astimezone(config.zona).date()
    return hoy.year - nacimiento.year - ((hoy.month, hoy.day) < (nacimiento.month, nacimiento.day))


def expediente(p: Paciente) -> e.ExpedienteDto:
    return e.ExpedienteDto(
        id=p.id, nombre=p.nombre, correo=p.usuario.correo if p.usuario else None,
        fecha_nacimiento=p.fecha_nacimiento, edad=edad(p.fecha_nacimiento), sexo=p.sexo,
        telefono=p.telefono, tipo_sangre=p.tipo_sangre, contacto_emergencia=p.contacto_emergencia,
        antecedentes=p.antecedentes, alergias=p.alergias, medicamentos=p.medicamentos,
    )


def cita(c: Cita) -> e.CitaDto:
    p, m = c.paciente, c.medico
    return e.CitaDto(
        id=c.id, fecha_hora=c.fecha_hora, duracion_min=c.duracion_min, motivo=c.motivo, estado=c.estado,
        notas=c.notas, paciente_id=p.id, paciente_nombre=p.nombre, paciente_edad=edad(p.fecha_nacimiento),
        medico_id=m.id, medico_nombre=m.nombre, especialidad=m.especialidad, consultorio=m.consultorio,
        evaluacion_id=c.evaluacion_id,
    )


def mensaje(m: MensajeChat) -> e.MensajeDto:
    return e.MensajeDto(id=m.id, autor=m.autor, contenido=m.contenido, creado_en=m.creado_en)


def seguimiento(s: Seguimiento) -> e.SeguimientoDto:
    return e.SeguimientoDto(
        id=s.id, nota=s.nota, indicaciones=s.indicaciones, estado_paciente=s.estado_paciente,
        proxima_revision=s.proxima_revision, medico_nombre=s.medico.nombre, evaluacion_id=s.evaluacion_id,
        creado_en=s.creado_en,
    )


def evaluacion(ev: Evaluacion) -> e.EvaluacionResumenDto:
    p = ev.paciente
    resumen = (ev.resultado_ia or {}).get("resumen")
    return e.EvaluacionResumenDto(
        id=ev.id, estado=ev.estado, urgencia=ev.urgencia, motivo=ev.motivo,
        resumen=str(resumen) if resumen else None, alarma_activada=ev.alarma_activada,
        creado_en=ev.creado_en, finalizado_en=ev.finalizado_en, paciente_id=p.id, paciente_nombre=p.nombre,
        paciente_edad=edad(p.fecha_nacimiento), medico_nombre=ev.medico.nombre if ev.medico else None,
    )


def medico(m: Medico) -> e.MedicoDto:
    u = m.usuario
    return e.MedicoDto(
        id=m.id, usuario_id=u.id, nombre=m.nombre, correo=u.correo, especialidad=m.especialidad,
        cedula_profesional=m.cedula_profesional, telefono=m.telefono, consultorio=m.consultorio,
        activo=u.activo, creado_en=m.creado_en, ultimo_acceso=u.ultimo_acceso,
    )


def revisiones(sesion: Session, evaluacion_id: int) -> list[e.RevisionDto]:
    filas = sesion.scalars(
        select(RevisionMedica).where(RevisionMedica.evaluacion_id == evaluacion_id)
        .order_by(RevisionMedica.creado_en.desc())
    ).all()
    salida = []
    for r in filas:
        m = sesion.scalar(select(Medico).where(Medico.usuario_id == r.medico_id))
        salida.append(e.RevisionDto(id=r.id, decision=r.decision, nota=r.nota,
                                    medico_nombre=m.nombre if m else "Médico", creado_en=r.creado_en))
    return salida


def mensajes(sesion: Session, evaluacion_id: int) -> list[MensajeChat]:
    return list(sesion.scalars(
        select(MensajeChat).where(MensajeChat.evaluacion_id == evaluacion_id).order_by(MensajeChat.id)
    ).all())


def contexto(p: Paciente) -> ContextoPaciente:
    primer = (p.nombre or "").strip().split()[0] if p.nombre and p.nombre.strip() else ""
    return ContextoPaciente(primer, edad(p.fecha_nacimiento), p.sexo, p.antecedentes, p.alergias, p.medicamentos)
