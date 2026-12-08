"""Tablas de la base de datos (SQLAlchemy). Equivalen al esquema original de PostgreSQL."""
from __future__ import annotations

import enum
from datetime import date, datetime
from typing import Optional

from sqlalchemy.dialects.postgresql import JSONB
from sqlalchemy import JSON, BigInteger, Boolean, Date, Enum, ForeignKey, Index, Integer, String, Text
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .db import Base, FechaHoraUtc, ahora

# BIGINT en PostgreSQL, INTEGER en SQLite (necesario para el autoincremento de SQLite).
Id = BigInteger().with_variant(Integer(), "sqlite")


class Rol(str, enum.Enum):
    PACIENTE = "PACIENTE"
    MEDICO = "MEDICO"
    ADMIN = "ADMIN"  # Jefe de departamento


class EstadoEvaluacion(str, enum.Enum):
    EN_CHAT = "EN_CHAT"
    PENDIENTE_REVISION = "PENDIENTE_REVISION"
    REVISADA = "REVISADA"
    CERRADA = "CERRADA"


class Urgencia(str, enum.Enum):
    BAJA = "BAJA"
    MEDIA = "MEDIA"
    ALTA = "ALTA"
    URGENTE = "URGENTE"

    @property
    def nivel(self) -> int:
        return list(Urgencia).index(self)


class AutorMensaje(str, enum.Enum):
    PACIENTE = "PACIENTE"
    IA = "IA"


class DecisionRevision(str, enum.Enum):
    CONFIRMA = "CONFIRMA"
    MODIFICA = "MODIFICA"
    DESCARTA = "DESCARTA"


class EstadoCita(str, enum.Enum):
    PROGRAMADA = "PROGRAMADA"
    EN_CURSO = "EN_CURSO"
    ATENDIDA = "ATENDIDA"
    CANCELADA = "CANCELADA"
    NO_ASISTIO = "NO_ASISTIO"


class EstadoPaciente(str, enum.Enum):
    MEJORA = "MEJORA"
    ESTABLE = "ESTABLE"
    EMPEORA = "EMPEORA"


def _enum(tipo, largo: int):
    """Enum guardado como texto con CHECK, para que funcione igual en SQLite y PostgreSQL."""
    return Enum(tipo, native_enum=False, length=largo, values_callable=lambda e: [x.value for x in e])


class Usuario(Base):
    __tablename__ = "usuario"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    correo: Mapped[str] = mapped_column(String(150), unique=True)
    password_hash: Mapped[str] = mapped_column(String(100))
    rol: Mapped[Rol] = mapped_column(_enum(Rol, 20))
    nombre: Mapped[Optional[str]] = mapped_column(String(120))
    activo: Mapped[bool] = mapped_column(Boolean, default=True)
    ultimo_acceso: Mapped[Optional[datetime]] = mapped_column(FechaHoraUtc)
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)


class Paciente(Base):
    __tablename__ = "paciente"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    usuario_id: Mapped[Optional[int]] = mapped_column(ForeignKey("usuario.id"), unique=True)
    nombre: Mapped[str] = mapped_column(String(120))
    fecha_nacimiento: Mapped[date] = mapped_column(Date)
    sexo: Mapped[Optional[str]] = mapped_column(String(10))
    antecedentes: Mapped[Optional[str]] = mapped_column(Text)
    alergias: Mapped[Optional[str]] = mapped_column(Text)
    medicamentos: Mapped[Optional[str]] = mapped_column(Text)
    es_ficticio: Mapped[bool] = mapped_column(Boolean, default=True)
    telefono: Mapped[Optional[str]] = mapped_column(String(20))
    tipo_sangre: Mapped[Optional[str]] = mapped_column(String(5))
    contacto_emergencia: Mapped[Optional[str]] = mapped_column(String(160))

    usuario: Mapped[Optional[Usuario]] = relationship()


class Medico(Base):
    __tablename__ = "medico"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    usuario_id: Mapped[int] = mapped_column(ForeignKey("usuario.id"), unique=True)
    nombre: Mapped[str] = mapped_column(String(120))
    especialidad: Mapped[str] = mapped_column(String(80))
    cedula_profesional: Mapped[str] = mapped_column(String(20), unique=True)
    telefono: Mapped[Optional[str]] = mapped_column(String(20))
    consultorio: Mapped[Optional[str]] = mapped_column(String(60))
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)

    usuario: Mapped[Usuario] = relationship()


class Evaluacion(Base):
    __tablename__ = "evaluacion"
    __table_args__ = (Index("idx_evaluacion_estado_urgencia", "estado", "urgencia"),)
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    paciente_id: Mapped[int] = mapped_column(ForeignKey("paciente.id"), index=True)
    estado: Mapped[EstadoEvaluacion] = mapped_column(_enum(EstadoEvaluacion, 20), default=EstadoEvaluacion.EN_CHAT)
    urgencia: Mapped[Optional[Urgencia]] = mapped_column(_enum(Urgencia, 10))
    # JSONB en PostgreSQL, texto JSON en SQLite.
    resultado_ia: Mapped[Optional[dict]] = mapped_column(JSON().with_variant(JSONB(), "postgresql"))
    alarma_activada: Mapped[bool] = mapped_column(Boolean, default=False)
    motivo: Mapped[Optional[str]] = mapped_column(String(250))
    medico_id: Mapped[Optional[int]] = mapped_column(ForeignKey("medico.id"))
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)
    finalizado_en: Mapped[Optional[datetime]] = mapped_column(FechaHoraUtc)

    paciente: Mapped[Paciente] = relationship()
    medico: Mapped[Optional[Medico]] = relationship()


class MensajeChat(Base):
    __tablename__ = "mensaje_chat"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    evaluacion_id: Mapped[int] = mapped_column(ForeignKey("evaluacion.id"), index=True)
    autor: Mapped[AutorMensaje] = mapped_column(_enum(AutorMensaje, 10))
    contenido: Mapped[str] = mapped_column(Text)
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)


class RevisionMedica(Base):
    __tablename__ = "revision_medica"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    evaluacion_id: Mapped[int] = mapped_column(ForeignKey("evaluacion.id"))
    # Referencia al usuario del médico (como en el esquema original).
    medico_id: Mapped[int] = mapped_column(ForeignKey("usuario.id"))
    decision: Mapped[DecisionRevision] = mapped_column(_enum(DecisionRevision, 15))
    nota: Mapped[str] = mapped_column(Text)
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)


class Cita(Base):
    __tablename__ = "cita"
    __table_args__ = (Index("idx_cita_medico_fecha", "medico_id", "fecha_hora"),)
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    paciente_id: Mapped[int] = mapped_column(ForeignKey("paciente.id"), index=True)
    medico_id: Mapped[int] = mapped_column(ForeignKey("medico.id"))
    evaluacion_id: Mapped[Optional[int]] = mapped_column(ForeignKey("evaluacion.id"))
    fecha_hora: Mapped[datetime] = mapped_column(FechaHoraUtc)
    duracion_min: Mapped[int] = mapped_column(Integer, default=30)
    motivo: Mapped[Optional[str]] = mapped_column(String(250))
    estado: Mapped[EstadoCita] = mapped_column(_enum(EstadoCita, 15), default=EstadoCita.PROGRAMADA)
    notas: Mapped[Optional[str]] = mapped_column(Text)
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)

    paciente: Mapped[Paciente] = relationship()
    medico: Mapped[Medico] = relationship()


class Seguimiento(Base):
    __tablename__ = "seguimiento"
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    paciente_id: Mapped[int] = mapped_column(ForeignKey("paciente.id"), index=True)
    medico_id: Mapped[int] = mapped_column(ForeignKey("medico.id"))
    evaluacion_id: Mapped[Optional[int]] = mapped_column(ForeignKey("evaluacion.id"))
    nota: Mapped[str] = mapped_column(Text)
    indicaciones: Mapped[Optional[str]] = mapped_column(Text)
    estado_paciente: Mapped[Optional[EstadoPaciente]] = mapped_column(_enum(EstadoPaciente, 15))
    proxima_revision: Mapped[Optional[date]] = mapped_column(Date)
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)

    medico: Mapped[Medico] = relationship()


class Auditoria(Base):
    __tablename__ = "auditoria"
    __table_args__ = (Index("idx_auditoria_usuario_fecha", "usuario_id", "creado_en"),)
    id: Mapped[int] = mapped_column(Id, primary_key=True, autoincrement=True)
    usuario_id: Mapped[Optional[int]] = mapped_column(ForeignKey("usuario.id"))
    accion: Mapped[str] = mapped_column(String(40))
    entidad: Mapped[str] = mapped_column(String(40))
    entidad_id: Mapped[Optional[int]] = mapped_column(Id)
    detalle: Mapped[Optional[str]] = mapped_column(String(300))
    creado_en: Mapped[datetime] = mapped_column(FechaHoraUtc, default=ahora)
