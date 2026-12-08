"""/api/admin — jefe de departamento: alta y control de médicos, bitácora de actividad."""
from __future__ import annotations

from datetime import date, datetime, time, timedelta
from typing import Optional

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from .. import auditoria
from .. import esquemas as e
from .. import mapeo
from ..config import config
from ..db import ahora, obtener_sesion
from ..modelos import Auditoria, EstadoEvaluacion, Evaluacion, Medico, Rol, Usuario
from ..seguridad import hash_password, requiere_rol

router = APIRouter(prefix="/api/admin", tags=["Jefe de departamento"])
solo_jefe = requiere_rol(Rol.ADMIN)

MAX_BITACORA = 500


def _medicos(sesion: Session) -> list[Medico]:
    return list(sesion.scalars(select(Medico).order_by(Medico.nombre)).all())


@router.get("/resumen", response_model=e.AdminResumenDto)
def resumen(_: Usuario = Depends(solo_jefe), sesion: Session = Depends(obtener_sesion)):
    todos = _medicos(sesion)
    inicio_hoy = datetime.combine(ahora().astimezone(config.zona).date(), time.min, tzinfo=config.zona)
    return e.AdminResumenDto(
        total_medicos=len(todos),
        medicos_activos=sum(1 for m in todos if m.usuario.activo),
        acciones_hoy=sesion.scalar(select(func.count()).select_from(Auditoria).where(Auditoria.creado_en >= inicio_hoy)),
        evaluaciones_pendientes=sesion.scalar(select(func.count()).select_from(Evaluacion).where(
            Evaluacion.estado == EstadoEvaluacion.PENDIENTE_REVISION)),
    )


@router.get("/medicos", response_model=list[e.MedicoDto])
def medicos(_: Usuario = Depends(solo_jefe), sesion: Session = Depends(obtener_sesion)):
    return [mapeo.medico(m) for m in _medicos(sesion)]


@router.post("/medicos", response_model=e.MedicoDto, status_code=status.HTTP_201_CREATED)
def alta(req: e.AltaMedicoRequest, jefe: Usuario = Depends(solo_jefe), sesion: Session = Depends(obtener_sesion)):
    correo = req.correo.strip().lower()
    if sesion.scalar(select(Usuario.id).where(func.lower(Usuario.correo) == correo)):
        raise HTTPException(status.HTTP_409_CONFLICT, "Ya existe una cuenta con ese correo.")
    if sesion.scalar(select(Medico.id).where(Medico.cedula_profesional == req.cedula_profesional.strip())):
        raise HTTPException(status.HTTP_409_CONFLICT, "Ya hay un médico registrado con esa cédula profesional.")
    u = Usuario(correo=correo, password_hash=hash_password(req.password_temporal), rol=Rol.MEDICO,
                nombre=req.nombre.strip())
    sesion.add(u)
    sesion.flush()
    m = Medico(usuario_id=u.id, nombre=u.nombre, especialidad=req.especialidad.strip(),
               cedula_profesional=req.cedula_profesional.strip(), telefono=req.telefono, consultorio=req.consultorio)
    sesion.add(m)
    sesion.flush()
    auditoria.registrar(sesion, jefe.id, auditoria.ALTA_MEDICO, "MEDICO", m.id, f"{m.nombre} · {m.especialidad}")
    sesion.commit()
    sesion.refresh(m)
    return mapeo.medico(m)


@router.patch("/medicos/{medico_id}/activo", response_model=e.MedicoDto)
def cambiar_activo(medico_id: int, req: e.CambioActivoRequest, jefe: Usuario = Depends(solo_jefe),
                   sesion: Session = Depends(obtener_sesion)):
    m = sesion.get(Medico, medico_id)
    if m is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Médico no encontrado")
    m.usuario.activo = req.activo
    auditoria.registrar(sesion, jefe.id, auditoria.CAMBIAR_ESTADO_MEDICO, "MEDICO", m.id,
                        ("Activado: " if req.activo else "Desactivado: ") + m.nombre)
    sesion.commit()
    return mapeo.medico(m)


@router.get("/bitacora", response_model=list[e.BitacoraDto])
def bitacora(medico_id: Optional[int] = Query(None, alias="medicoId"), desde: Optional[date] = None,
             hasta: Optional[date] = None, accion: Optional[str] = None,
             _: Usuario = Depends(solo_jefe), sesion: Session = Depends(obtener_sesion)):
    """Actividad de los médicos entre dos fechas (inclusive), opcionalmente de un solo médico."""
    fin = hasta or ahora().astimezone(config.zona).date()
    inicio = desde or fin - timedelta(days=7)
    if inicio > fin:
        raise HTTPException(status.HTTP_400_BAD_REQUEST, "La fecha inicial no puede ser posterior a la final.")
    i = datetime.combine(inicio, time.min, tzinfo=config.zona)
    f = datetime.combine(fin + timedelta(days=1), time.min, tzinfo=config.zona)

    nombres = {m.usuario_id: m.nombre for m in _medicos(sesion)}
    consulta = select(Auditoria).where(Auditoria.creado_en >= i, Auditoria.creado_en < f)
    if medico_id is not None:
        m = sesion.get(Medico, medico_id)
        if m is None:
            raise HTTPException(status.HTTP_404_NOT_FOUND, "Médico no encontrado")
        consulta = consulta.where(Auditoria.usuario_id == m.usuario_id)
    else:
        consulta = consulta.join(Usuario, Usuario.id == Auditoria.usuario_id).where(Usuario.rol == Rol.MEDICO)
    if accion and accion.strip():
        consulta = consulta.where(Auditoria.accion == accion.strip().upper())
    filas = sesion.scalars(consulta.order_by(Auditoria.creado_en.desc()).limit(MAX_BITACORA)).all()
    return [
        e.BitacoraDto(id=a.id, fecha=a.creado_en, usuario_id=a.usuario_id, nombre=nombres.get(a.usuario_id, "—"),
                      accion=a.accion, entidad=a.entidad, entidad_id=a.entidad_id, detalle=a.detalle)
        for a in filas
    ]
