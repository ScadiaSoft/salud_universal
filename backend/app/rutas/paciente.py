"""/api/paciente — dashboard, expediente, citas, resultados, seguimiento y chat con el asistente."""
from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Response, status
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from .. import auditoria, mapeo
from .. import esquemas as e
from ..db import ahora, obtener_sesion
from ..ia import alarmas, asistente
from ..modelos import (
    AutorMensaje, Cita, EstadoCita, EstadoEvaluacion, Evaluacion, MensajeChat, Paciente, Rol, Seguimiento,
    Urgencia, Usuario,
)
from ..seguridad import requiere_rol

router = APIRouter(prefix="/api/paciente", tags=["Paciente"])
solo_paciente = requiere_rol(Rol.PACIENTE)

# Respuestas mínimas del paciente antes de poder enviar la evaluación al médico.
MINIMO_RESPUESTAS = 3


def paciente_de(sesion: Session, usuario: Usuario) -> Paciente:
    p = sesion.scalar(select(Paciente).where(Paciente.usuario_id == usuario.id))
    if p is None:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Expediente del paciente no encontrado")
    return p


def _evaluaciones(sesion: Session, paciente_id: int) -> list[Evaluacion]:
    return list(sesion.scalars(
        select(Evaluacion).where(Evaluacion.paciente_id == paciente_id).order_by(Evaluacion.creado_en.desc())
    ).all())


def _citas(sesion: Session, paciente_id: int) -> list[Cita]:
    return list(sesion.scalars(
        select(Cita).where(Cita.paciente_id == paciente_id).order_by(Cita.fecha_hora.desc())
    ).all())


def _seguimientos(sesion: Session, paciente_id: int) -> list[Seguimiento]:
    return list(sesion.scalars(
        select(Seguimiento).where(Seguimiento.paciente_id == paciente_id).order_by(Seguimiento.creado_en.desc())
    ).all())


@router.get("/dashboard", response_model=e.PacienteDashboardDto)
def dashboard(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    p = paciente_de(sesion, usuario)
    momento = ahora()
    futuras = [c for c in _citas(sesion, p.id) if c.estado == EstadoCita.PROGRAMADA and c.fecha_hora > momento]
    proxima = min(futuras, key=lambda c: c.fecha_hora) if futuras else None
    segs = _seguimientos(sesion, p.id)
    evals = [x for x in _evaluaciones(sesion, p.id) if x.estado != EstadoEvaluacion.EN_CHAT]
    chat_activo = sesion.scalar(select(func.count()).select_from(Evaluacion).where(
        Evaluacion.paciente_id == p.id, Evaluacion.estado == EstadoEvaluacion.EN_CHAT)) > 0
    return e.PacienteDashboardDto(
        nombre=p.nombre,
        proxima_cita=mapeo.cita(proxima) if proxima else None,
        ultimo_seguimiento=mapeo.seguimiento(segs[0]) if segs else None,
        evaluaciones_recientes=[mapeo.evaluacion(x) for x in evals[:3]],
        total_evaluaciones=len(evals),
        en_revision=sum(1 for x in evals if x.estado == EstadoEvaluacion.PENDIENTE_REVISION),
        tiene_chat_activo=chat_activo,
    )


@router.get("/expediente", response_model=e.ExpedienteDto)
def expediente(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    return mapeo.expediente(paciente_de(sesion, usuario))


@router.put("/expediente", response_model=e.ExpedienteDto)
def actualizar_expediente(req: e.ExpedienteUpdate, usuario: Usuario = Depends(solo_paciente),
                          sesion: Session = Depends(obtener_sesion)):
    p = paciente_de(sesion, usuario)
    limpio = lambda s: s.strip() if s and s.strip() else None  # noqa: E731
    p.telefono = limpio(req.telefono)
    p.tipo_sangre = limpio(req.tipo_sangre)
    p.contacto_emergencia = limpio(req.contacto_emergencia)
    p.antecedentes = limpio(req.antecedentes)
    p.alergias = limpio(req.alergias)
    p.medicamentos = limpio(req.medicamentos)
    auditoria.registrar(sesion, usuario.id, auditoria.ACTUALIZAR_EXPEDIENTE, "PACIENTE", p.id)
    sesion.commit()
    return mapeo.expediente(p)


@router.get("/citas", response_model=list[e.CitaDto])
def citas(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    return [mapeo.cita(c) for c in _citas(sesion, paciente_de(sesion, usuario).id)]


@router.get("/seguimientos", response_model=list[e.SeguimientoDto])
def seguimientos(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    return [mapeo.seguimiento(s) for s in _seguimientos(sesion, paciente_de(sesion, usuario).id)]


@router.get("/evaluaciones", response_model=list[e.EvaluacionResumenDto])
def evaluaciones(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    p = paciente_de(sesion, usuario)
    return [mapeo.evaluacion(x) for x in _evaluaciones(sesion, p.id) if x.estado != EstadoEvaluacion.EN_CHAT]


@router.get("/evaluaciones/{evaluacion_id}", response_model=e.EvaluacionDetalleDto)
def evaluacion(evaluacion_id: int, usuario: Usuario = Depends(solo_paciente),
               sesion: Session = Depends(obtener_sesion)):
    """Detalle para el paciente: oculta los diagnósticos diferenciales, que son solo para el médico."""
    p = paciente_de(sesion, usuario)
    ev = sesion.get(Evaluacion, evaluacion_id)
    if ev is None or ev.paciente_id != p.id:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Evaluación no encontrada")
    resultado = dict(ev.resultado_ia or {})
    resultado.pop("posiblesCausas", None)
    resultado.pop("motor", None)
    return e.EvaluacionDetalleDto(
        resumen=mapeo.evaluacion(ev), resultado_ia=resultado,
        mensajes=[mapeo.mensaje(m) for m in mapeo.mensajes(sesion, ev.id)],
        revisiones=mapeo.revisiones(sesion, ev.id), paciente=None,
    )


# ---------------- Asistente (chatbot) ----------------

def _respuestas_paciente(sesion: Session, evaluacion_id: int) -> int:
    return sesion.scalar(select(func.count()).select_from(MensajeChat).where(
        MensajeChat.evaluacion_id == evaluacion_id, MensajeChat.autor == AutorMensaje.PACIENTE))


def _puede_finalizar(sesion: Session, ev: Evaluacion) -> bool:
    return ev.alarma_activada or _respuestas_paciente(sesion, ev.id) >= MINIMO_RESPUESTAS


def _chat(sesion: Session, ev: Evaluacion) -> e.ChatDto:
    return e.ChatDto(evaluacion_id=ev.id, estado=ev.estado, alarma_activada=ev.alarma_activada,
                     puede_finalizar=_puede_finalizar(sesion, ev),
                     mensajes=[mapeo.mensaje(m) for m in mapeo.mensajes(sesion, ev.id)])


def _abierta(sesion: Session, paciente_id: int) -> Evaluacion | None:
    return sesion.scalar(select(Evaluacion).where(
        Evaluacion.paciente_id == paciente_id, Evaluacion.estado == EstadoEvaluacion.EN_CHAT,
    ).order_by(Evaluacion.creado_en.desc()).limit(1))


def _abierta_del_paciente(sesion: Session, usuario: Usuario, evaluacion_id: int) -> Evaluacion:
    p = paciente_de(sesion, usuario)
    ev = sesion.get(Evaluacion, evaluacion_id)
    if ev is None or ev.paciente_id != p.id:
        raise HTTPException(status.HTTP_404_NOT_FOUND, "Evaluación no encontrada")
    if ev.estado != EstadoEvaluacion.EN_CHAT:
        raise HTTPException(status.HTTP_409_CONFLICT, "Esta evaluación ya fue enviada al médico.")
    return ev


def _guardar(sesion: Session, evaluacion_id: int, autor: AutorMensaje, contenido: str) -> MensajeChat:
    m = MensajeChat(evaluacion_id=evaluacion_id, autor=autor, contenido=contenido)
    sesion.add(m)
    sesion.flush()
    return m


@router.get("/chat", response_model=e.ChatDto, responses={204: {"description": "Sin conversación abierta"}})
def chat_activo(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    ev = _abierta(sesion, paciente_de(sesion, usuario).id)
    if ev is None:
        return Response(status_code=status.HTTP_204_NO_CONTENT)
    return _chat(sesion, ev)


@router.post("/chat", response_model=e.ChatDto)
def iniciar_chat(usuario: Usuario = Depends(solo_paciente), sesion: Session = Depends(obtener_sesion)):
    """Devuelve la conversación abierta o crea una nueva con el saludo del asistente."""
    p = paciente_de(sesion, usuario)
    ev = _abierta(sesion, p.id)
    if ev is None:
        ev = Evaluacion(paciente_id=p.id)
        sesion.add(ev)
        sesion.flush()
        _guardar(sesion, ev.id, AutorMensaje.IA, asistente.saludo(mapeo.contexto(p)))
        sesion.commit()
    return _chat(sesion, ev)


@router.post("/chat/{evaluacion_id}/mensajes", response_model=e.ChatRespuestaDto)
def enviar_mensaje(evaluacion_id: int, req: e.MensajeRequest, usuario: Usuario = Depends(solo_paciente),
                   sesion: Session = Depends(obtener_sesion)):
    ev = _abierta_del_paciente(sesion, usuario, evaluacion_id)
    texto = req.contenido.strip()
    del_paciente = _guardar(sesion, ev.id, AutorMensaje.PACIENTE, texto)
    if ev.motivo is None:
        ev.motivo = texto if len(texto) <= 250 else texto[:247] + "..."

    alarma = alarmas.detectar(texto)
    if alarma:
        ev.alarma_activada = True
        ev.urgencia = Urgencia.URGENTE
        respuesta = alarma.mensaje
    else:
        respuesta = asistente.responder(mapeo.contexto(ev.paciente), mapeo.mensajes(sesion, ev.id))
    ia = _guardar(sesion, ev.id, AutorMensaje.IA, respuesta)
    sesion.commit()
    return e.ChatRespuestaDto(mensaje_paciente=mapeo.mensaje(del_paciente), respuesta=mapeo.mensaje(ia),
                              alarma=alarma is not None, puede_finalizar=_puede_finalizar(sesion, ev))


@router.post("/chat/{evaluacion_id}/finalizar", response_model=e.EvaluacionResumenDto)
def finalizar_chat(evaluacion_id: int, usuario: Usuario = Depends(solo_paciente),
                   sesion: Session = Depends(obtener_sesion)):
    ev = _abierta_del_paciente(sesion, usuario, evaluacion_id)
    if not _puede_finalizar(sesion, ev):
        raise HTTPException(status.HTTP_400_BAD_REQUEST,
                            f"Responde al menos {MINIMO_RESPUESTAS} preguntas del asistente antes de enviar tu evaluación.")
    resultado = asistente.evaluar(mapeo.contexto(ev.paciente), mapeo.mensajes(sesion, ev.id), ev.alarma_activada)
    ev.resultado_ia = resultado
    ev.urgencia = Urgencia(resultado["urgencia"])
    ev.estado = EstadoEvaluacion.PENDIENTE_REVISION
    ev.finalizado_en = ahora()
    auditoria.registrar(sesion, usuario.id, auditoria.FINALIZAR_EVALUACION, "EVALUACION", ev.id,
                        f"Urgencia {resultado['urgencia']}")
    sesion.commit()
    return mapeo.evaluacion(ev)
