"""Datos que entran y salen de la API. Los nombres viajan en camelCase, como los espera el frontend Angular."""
from __future__ import annotations

from datetime import date, datetime
from typing import Any, Optional

from pydantic import BaseModel, ConfigDict, EmailStr, Field, field_validator
from pydantic.alias_generators import to_camel

from .modelos import (
    AutorMensaje, DecisionRevision, EstadoCita, EstadoEvaluacion, EstadoPaciente, Rol, Urgencia,
)


class Esquema(BaseModel):
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True, from_attributes=True)


# ---------------- Autenticación ----------------

class LoginRequest(Esquema):
    correo: EmailStr
    password: str = Field(min_length=1)


class RegistroPacienteRequest(Esquema):
    nombre: str = Field(min_length=1, max_length=120)
    correo: EmailStr
    password: str = Field(min_length=8, max_length=72)
    fecha_nacimiento: date
    sexo: Optional[str] = Field(default=None, max_length=10)

    @field_validator("fecha_nacimiento")
    @classmethod
    def en_el_pasado(cls, v: date) -> date:
        if v >= date.today():
            raise ValueError("debe ser una fecha pasada")
        return v


class UsuarioDto(Esquema):
    id: int
    correo: str
    rol: Rol
    nombre: Optional[str]


class AuthResponse(Esquema):
    token: str
    usuario: UsuarioDto


# ---------------- Expediente ----------------

class ExpedienteDto(Esquema):
    id: int
    nombre: str
    correo: Optional[str]
    fecha_nacimiento: date
    edad: Optional[int]
    sexo: Optional[str]
    telefono: Optional[str]
    tipo_sangre: Optional[str]
    contacto_emergencia: Optional[str]
    antecedentes: Optional[str]
    alergias: Optional[str]
    medicamentos: Optional[str]


class ExpedienteUpdate(Esquema):
    telefono: Optional[str] = Field(default=None, max_length=20)
    tipo_sangre: Optional[str] = Field(default=None, max_length=5)
    contacto_emergencia: Optional[str] = Field(default=None, max_length=160)
    antecedentes: Optional[str] = Field(default=None, max_length=4000)
    alergias: Optional[str] = Field(default=None, max_length=2000)
    medicamentos: Optional[str] = Field(default=None, max_length=2000)


# ---------------- Citas ----------------

class CitaDto(Esquema):
    id: int
    fecha_hora: datetime
    duracion_min: int
    motivo: Optional[str]
    estado: EstadoCita
    notas: Optional[str]
    paciente_id: int
    paciente_nombre: str
    paciente_edad: Optional[int]
    medico_id: int
    medico_nombre: str
    especialidad: str
    consultorio: Optional[str]
    evaluacion_id: Optional[int]


class CitaRequest(Esquema):
    paciente_id: int
    fecha_hora: datetime
    duracion_min: Optional[int] = Field(default=30, ge=10, le=240)
    motivo: Optional[str] = Field(default=None, max_length=250)
    evaluacion_id: Optional[int] = None


class CambioEstadoCita(Esquema):
    estado: EstadoCita
    notas: Optional[str] = Field(default=None, max_length=2000)


# ---------------- Evaluaciones y chat ----------------

class MensajeDto(Esquema):
    id: int
    autor: AutorMensaje
    contenido: str
    creado_en: datetime


class EvaluacionResumenDto(Esquema):
    id: int
    estado: EstadoEvaluacion
    urgencia: Optional[Urgencia]
    motivo: Optional[str]
    resumen: Optional[str]
    alarma_activada: bool
    creado_en: datetime
    finalizado_en: Optional[datetime]
    paciente_id: int
    paciente_nombre: str
    paciente_edad: Optional[int]
    medico_nombre: Optional[str]


class RevisionDto(Esquema):
    id: int
    decision: DecisionRevision
    nota: str
    medico_nombre: str
    creado_en: datetime


class EvaluacionDetalleDto(Esquema):
    resumen: EvaluacionResumenDto
    resultado_ia: dict[str, Any]
    mensajes: list[MensajeDto]
    revisiones: list[RevisionDto]
    paciente: Optional[ExpedienteDto]


class ChatDto(Esquema):
    evaluacion_id: int
    estado: EstadoEvaluacion
    alarma_activada: bool
    puede_finalizar: bool
    mensajes: list[MensajeDto]


class MensajeRequest(Esquema):
    contenido: str = Field(max_length=2000)

    @field_validator("contenido")
    @classmethod
    def no_vacio(cls, v: str) -> str:
        if not v.strip():
            raise ValueError("no puede estar vacío")
        return v


class ChatRespuestaDto(Esquema):
    mensaje_paciente: MensajeDto
    respuesta: MensajeDto
    alarma: bool
    puede_finalizar: bool


class RevisionRequest(Esquema):
    decision: DecisionRevision
    nota: str = Field(min_length=1, max_length=4000)
    urgencia: Optional[Urgencia] = None


# ---------------- Seguimiento ----------------

class SeguimientoDto(Esquema):
    id: int
    nota: str
    indicaciones: Optional[str]
    estado_paciente: Optional[EstadoPaciente]
    proxima_revision: Optional[date]
    medico_nombre: str
    evaluacion_id: Optional[int]
    creado_en: datetime


class SeguimientoRequest(Esquema):
    nota: str = Field(min_length=1, max_length=4000)
    indicaciones: Optional[str] = Field(default=None, max_length=4000)
    estado_paciente: Optional[EstadoPaciente] = None
    proxima_revision: Optional[date] = None
    evaluacion_id: Optional[int] = None


# ---------------- Dashboards ----------------

class PacienteDashboardDto(Esquema):
    nombre: str
    proxima_cita: Optional[CitaDto]
    ultimo_seguimiento: Optional[SeguimientoDto]
    evaluaciones_recientes: list[EvaluacionResumenDto]
    total_evaluaciones: int
    en_revision: int
    tiene_chat_activo: bool


class MedicoDashboardDto(Esquema):
    nombre: str
    especialidad: str
    citas_hoy: int
    citas_pendientes_hoy: int
    evaluaciones_pendientes: int
    urgentes_pendientes: int
    pacientes_en_seguimiento: int
    proximas_citas: list[CitaDto]
    evaluaciones_prioritarias: list[EvaluacionResumenDto]


class PacienteResumenDto(Esquema):
    id: int
    nombre: str
    edad: Optional[int]
    sexo: Optional[str]
    ultima_urgencia: Optional[Urgencia]
    ultima_evaluacion: Optional[datetime]
    ultimo_seguimiento: Optional[datetime]
    estado_paciente: Optional[EstadoPaciente]
    proxima_cita: Optional[datetime]


class PacienteDetalleDto(Esquema):
    expediente: ExpedienteDto
    evaluaciones: list[EvaluacionResumenDto]
    seguimientos: list[SeguimientoDto]
    citas: list[CitaDto]


# ---------------- Jefe de departamento ----------------

class MedicoDto(Esquema):
    id: int
    usuario_id: int
    nombre: str
    correo: str
    especialidad: str
    cedula_profesional: str
    telefono: Optional[str]
    consultorio: Optional[str]
    activo: bool
    creado_en: datetime
    ultimo_acceso: Optional[datetime]


class AltaMedicoRequest(Esquema):
    nombre: str = Field(min_length=1, max_length=120)
    correo: EmailStr
    password_temporal: str = Field(min_length=8, max_length=72)
    especialidad: str = Field(min_length=1, max_length=80)
    cedula_profesional: str = Field(pattern=r"^\d{7,8}$")
    telefono: Optional[str] = Field(default=None, max_length=20)
    consultorio: Optional[str] = Field(default=None, max_length=60)


class CambioActivoRequest(Esquema):
    activo: bool


class BitacoraDto(Esquema):
    id: int
    fecha: datetime
    usuario_id: Optional[int]
    nombre: str
    accion: str
    entidad: str
    entidad_id: Optional[int]
    detalle: Optional[str]


class AdminResumenDto(Esquema):
    total_medicos: int
    medicos_activos: int
    acciones_hoy: int
    evaluaciones_pendientes: int
