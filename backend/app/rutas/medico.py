"""/api/medico — citas del día, bandeja de evaluaciones de la IA y seguimiento de pacientes."""
from __future__ import annotations

from datetime import date, datetime, time, timedelta
from typing import Literal, Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from .. import auditoria, mapeo
from .. import esquemas as e
from ..config import config
from ..db import ahora, obtener_sesion
from ..modelos import (
    Cita, DecisionRevision, EstadoCita, EstadoEvaluacion, Evaluacion, Medico, Paciente, RevisionMedica, Rol,
    Seguimiento, Urgencia, Usuario,
)
from ..seguridad import requiere_rol

router = APIRouter(prefix="/api/medico", tags=["Médico"])
solo_medico = requiere_rol(Rol.MEDICO)

ACTIVAS = (EstadoCita.PROGRAMADA, EstadoCita.EN_CURSO)


def medico_de(sesion: Session, usuario: Usuario) -> Medico:
    m = sesion.scalar(select(Medico).where(Medico.usuario_id == usuario.id))
    if m is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Perfil de médico no encontrado")
    return m


def _prioridad(ev: Evaluacion):
    """Más urgente primero; a igual urgencia, la más antigua primero."""
    return (-(ev.urgencia.nivel if ev.urgencia else -1), ev.creado_en)


def _hoy() -> date:
    return ahora().astimezone(config.zona).date()


def _citas_del_dia(sesion: Session, m: Medico, dia: date) -> list[Cita]:
    desde = datetime.combine(dia, time.min, tzinfo=config.zona)
    hasta = desde + timedelta(days=1)
    return list(sesion.scalars(
        select(Cita).where(Cita.medico_id == m.id, Cita.fecha_hora >= desde, Cita.fecha_hora < hasta)
        .order_by(Cita.fecha_hora)
    ).all())


def _pendientes(sesion: Session) -> list[Evaluacion]:
    lista = list(sesion.scalars(
        select(Evaluacion).where(Evaluacion.estado == EstadoEvaluacion.PENDIENTE_REVISION)
    ).all())
    return sorted(lista, key=_prioridad)


def _ids_pacientes(sesion: Session, m: Medico) -> set[int]:
    ids = set(sesion.scalars(select(Cita.paciente_id).where(Cita.medico_id == m.id)).all())
    ids |= set(sesion.scalars(select(Evaluacion.paciente_id).where(Evaluacion.medico_id == m.id)).all())
    ids |= set(sesion.scalars(select(Seguimiento.paciente_id).where(Seguimiento.medico_id == m.id)).all())
    return ids


def _verificar_acceso(sesion: Session, m: Medico, paciente_id: int) -> None:
    """Un médico solo accede a pacientes con los que tiene relación o con una evaluación esperando revisión."""
    if paciente_id in _ids_pacientes(sesion, m):
        return
    pendiente = sesion.scalar(select(Evaluacion.id).where(
        Evaluacion.paciente_id == paciente_id, Evaluacion.estado == EstadoEvaluacion.PENDIENTE_REVISION).limit(1))
    if pendiente is None:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "No tienes relación clínica con este paciente.")


# ---------------- Dashboard ----------------

@router.get("/dashboard", response_model=e.MedicoDashboardDto)
def dashboard(usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    hoy = _citas_del_dia(sesion, m, _hoy())
    momento = ahora()
    activas = [c for c in hoy if c.estado in ACTIVAS]
    proximas = [c for c in activas if c.fecha_hora + timedelta(minutes=c.duracion_min) > momento][:4]
    pendientes = _pendientes(sesion)
    urgentes = sum(1 for x in pendientes if x.urgencia in (Urgencia.URGENTE, Urgencia.ALTA))
    return e.MedicoDashboardDto(
        nombre=m.nombre, especialidad=m.especialidad, citas_hoy=len(hoy), citas_pendientes_hoy=len(activas),
        evaluaciones_pendientes=len(pendientes), urgentes_pendientes=urgentes,
        pacientes_en_seguimiento=len(_ids_pacientes(sesion, m)),
        proximas_citas=[mapeo.cita(c) for c in proximas],
        evaluaciones_prioritarias=[mapeo.evaluacion(x) for x in pendientes[:5]],
    )


# ---------------- Citas ----------------

@router.get("/citas", response_model=list[e.CitaDto])
def citas(fecha: Optional[date] = None, usuario: Usuario = Depends(solo_medico),
          sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    return [mapeo.cita(c) for c in _citas_del_dia(sesion, m, fecha or _hoy())]


@router.post("/citas", response_model=e.CitaDto, status_code=status.HTTP_201_CREATED)
def agendar(req: e.CitaRequest, usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    _verificar_acceso(sesion, m, req.paciente_id)
    fecha_hora = req.fecha_hora if req.fecha_hora.tzinfo else req.fecha_hora.replace(tzinfo=config.zona)
    if fecha_hora < ahora():
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "La cita debe ser en una fecha futura.")
    ocupado = sesion.scalar(select(Cita.id).where(
        Cita.medico_id == m.id, Cita.fecha_hora == fecha_hora,
        Cita.estado.not_in([EstadoCita.CANCELADA, EstadoCita.NO_ASISTIO])).limit(1))
    if ocupado:
        raise HTTPException(status.HTTP_409_CONFLICT, "Ya tienes una cita agendada en ese horario.")
    p = sesion.get(Paciente, req.paciente_id)
    if p is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Paciente no encontrado")
    c = Cita(paciente_id=p.id, medico_id=m.id, fecha_hora=fecha_hora, duracion_min=req.duracion_min or 30,
             motivo=req.motivo, evaluacion_id=req.evaluacion_id)
    sesion.add(c)
    sesion.flush()
    auditoria.registrar(sesion, usuario.id, auditoria.AGENDAR_CITA, "CITA", c.id, p.nombre)
    sesion.commit()
    return mapeo.cita(c)


@router.patch("/citas/{cita_id}", response_model=e.CitaDto)
def cambiar_estado_cita(cita_id: int, req: e.CambioEstadoCita, usuario: Usuario = Depends(solo_medico),
                        sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    c = sesion.get(Cita, cita_id)
    if c is None or c.medico_id != m.id:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Cita no encontrada")
    c.estado = req.estado
    if req.notas and req.notas.strip():
        c.notas = req.notas.strip()
    auditoria.registrar(sesion, usuario.id, auditoria.ACTUALIZAR_CITA, "CITA", c.id,
                        f"Estado {req.estado.value} · {c.paciente.nombre}")
    sesion.commit()
    return mapeo.cita(c)


# ---------------- Evaluaciones de la IA ----------------

@router.get("/evaluaciones", response_model=list[e.EvaluacionResumenDto])
def bandeja(filtro: Literal["pendientes", "revisadas"] = Query("pendientes"),
            usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    if filtro == "revisadas":
        lista = sesion.scalars(select(Evaluacion).where(Evaluacion.medico_id == m.id)
                               .order_by(Evaluacion.creado_en.desc())).all()
    else:
        lista = _pendientes(sesion)
    return [mapeo.evaluacion(x) for x in lista]


@router.get("/evaluaciones/{evaluacion_id}", response_model=e.EvaluacionDetalleDto)
def evaluacion(evaluacion_id: int, usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    ev = sesion.get(Evaluacion, evaluacion_id)
    if ev is None or ev.estado == EstadoEvaluacion.EN_CHAT:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Evaluación no encontrada")
    if ev.estado != EstadoEvaluacion.PENDIENTE_REVISION:
        _verificar_acceso(sesion, m, ev.paciente_id)
    auditoria.registrar(sesion, usuario.id, auditoria.VER_EVALUACION, "EVALUACION", ev.id, ev.paciente.nombre)
    sesion.commit()
    return e.EvaluacionDetalleDto(
        resumen=mapeo.evaluacion(ev), resultado_ia=dict(ev.resultado_ia or {}),
        mensajes=[mapeo.mensaje(x) for x in mapeo.mensajes(sesion, ev.id)],
        revisiones=mapeo.revisiones(sesion, ev.id), paciente=mapeo.expediente(ev.paciente),
    )


@router.post("/evaluaciones/{evaluacion_id}/revision", response_model=e.EvaluacionResumenDto)
def revisar(evaluacion_id: int, req: e.RevisionRequest, usuario: Usuario = Depends(solo_medico),
            sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    ev = sesion.get(Evaluacion, evaluacion_id)
    if ev is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Evaluación no encontrada")
    if ev.estado == EstadoEvaluacion.EN_CHAT:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "El paciente aún no envía esta evaluación.")
    if ev.medico_id is not None and ev.medico_id != m.id:
        raise HTTPException(status.HTTP_409_CONFLICT, f"Esta evaluación ya fue revisada por {ev.medico.nombre}.")
    sesion.add(RevisionMedica(evaluacion_id=ev.id, medico_id=usuario.id, decision=req.decision, nota=req.nota.strip()))
    if req.decision == DecisionRevision.MODIFICA and req.urgencia is not None:
        ev.urgencia = req.urgencia
    ev.medico_id = m.id
    ev.estado = EstadoEvaluacion.CERRADA if req.decision == DecisionRevision.DESCARTA else EstadoEvaluacion.REVISADA
    auditoria.registrar(sesion, usuario.id, auditoria.REVISAR_EVALUACION, "EVALUACION", ev.id,
                        f"{req.decision.value} · {ev.paciente.nombre}")
    sesion.commit()
    sesion.refresh(ev)
    return mapeo.evaluacion(ev)


# ---------------- Pacientes y seguimiento ----------------

@router.get("/pacientes", response_model=list[e.PacienteResumenDto])
def pacientes(usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    ids = _ids_pacientes(sesion, m)
    if not ids:
        return []
    momento = ahora()
    salida = []
    for p in sesion.scalars(select(Paciente).where(Paciente.id.in_(ids)).order_by(Paciente.nombre)).all():
        evals = sesion.scalars(select(Evaluacion).where(
            Evaluacion.paciente_id == p.id, Evaluacion.estado != EstadoEvaluacion.EN_CHAT,
        ).order_by(Evaluacion.creado_en.desc())).all()
        seg = sesion.scalar(select(Seguimiento).where(Seguimiento.paciente_id == p.id)
                            .order_by(Seguimiento.creado_en.desc()).limit(1))
        proxima = sesion.scalar(select(Cita.fecha_hora).where(
            Cita.paciente_id == p.id, Cita.estado == EstadoCita.PROGRAMADA, Cita.fecha_hora > momento,
        ).order_by(Cita.fecha_hora).limit(1))
        salida.append(e.PacienteResumenDto(
            id=p.id, nombre=p.nombre, edad=mapeo.edad(p.fecha_nacimiento), sexo=p.sexo,
            ultima_urgencia=evals[0].urgencia if evals else None,
            ultima_evaluacion=evals[0].creado_en if evals else None,
            ultimo_seguimiento=seg.creado_en if seg else None,
            estado_paciente=seg.estado_paciente if seg else None,
            proxima_cita=proxima,
        ))
    return salida


@router.get("/pacientes/{paciente_id}", response_model=e.PacienteDetalleDto)
def paciente(paciente_id: int, usuario: Usuario = Depends(solo_medico), sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    _verificar_acceso(sesion, m, paciente_id)
    p = sesion.get(Paciente, paciente_id)
    if p is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Paciente no encontrado")
    auditoria.registrar(sesion, usuario.id, auditoria.VER_EXPEDIENTE, "PACIENTE", p.id, p.nombre)
    sesion.commit()
    evals = sesion.scalars(select(Evaluacion).where(
        Evaluacion.paciente_id == p.id, Evaluacion.estado != EstadoEvaluacion.EN_CHAT,
    ).order_by(Evaluacion.creado_en.desc())).all()
    segs = sesion.scalars(select(Seguimiento).where(Seguimiento.paciente_id == p.id)
                          .order_by(Seguimiento.creado_en.desc())).all()
    cits = sesion.scalars(select(Cita).where(Cita.paciente_id == p.id).order_by(Cita.fecha_hora.desc())).all()
    return e.PacienteDetalleDto(
        expediente=mapeo.expediente(p), evaluaciones=[mapeo.evaluacion(x) for x in evals],
        seguimientos=[mapeo.seguimiento(s) for s in segs], citas=[mapeo.cita(c) for c in cits],
    )


@router.post("/pacientes/{paciente_id}/seguimientos", response_model=e.SeguimientoDto,
             status_code=status.HTTP_201_CREATED)
def registrar_seguimiento(paciente_id: int, req: e.SeguimientoRequest, usuario: Usuario = Depends(solo_medico),
                          sesion: Session = Depends(obtener_sesion)):
    m = medico_de(sesion, usuario)
    _verificar_acceso(sesion, m, paciente_id)
    p = sesion.get(Paciente, paciente_id)
    if p is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Paciente no encontrado")
    if req.proxima_revision and req.proxima_revision < _hoy():
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "La próxima revisión no puede ser en el pasado.")
    s = Seguimiento(
        paciente_id=p.id, medico_id=m.id, evaluacion_id=req.evaluacion_id, nota=req.nota.strip(),
        indicaciones=req.indicaciones.strip() if req.indicaciones and req.indicaciones.strip() else None,
        estado_paciente=req.estado_paciente, proxima_revision=req.proxima_revision,
    )
    sesion.add(s)
    sesion.flush()
    auditoria.registrar(sesion, usuario.id, auditoria.REGISTRAR_SEGUIMIENTO, "PACIENTE", p.id, p.nombre)
    sesion.commit()
    return mapeo.seguimiento(s)
