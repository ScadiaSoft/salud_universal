"""Conexión a la base de datos (SQLite por defecto o PostgreSQL)."""
from __future__ import annotations

from collections.abc import Iterator
from datetime import datetime, timezone

from sqlalchemy import DateTime, create_engine, event
from sqlalchemy.orm import DeclarativeBase, Session, sessionmaker
from sqlalchemy.types import TypeDecorator

from .config import config


class Base(DeclarativeBase):
    pass


class FechaHoraUtc(TypeDecorator):
    """Guarda fechas en UTC y las devuelve con zona horaria, igual en SQLite que en PostgreSQL."""

    impl = DateTime(timezone=True)
    cache_ok = True

    def process_bind_param(self, valor: datetime | None, dialect):
        if valor is None:
            return None
        if valor.tzinfo is None:
            valor = valor.replace(tzinfo=timezone.utc)
        valor = valor.astimezone(timezone.utc)
        return valor.replace(tzinfo=None) if dialect.name == "sqlite" else valor

    def process_result_value(self, valor: datetime | None, dialect):
        if valor is None:
            return None
        return valor.replace(tzinfo=timezone.utc) if valor.tzinfo is None else valor.astimezone(timezone.utc)


def crear_motor(url: str):
    es_sqlite = url.startswith("sqlite")
    motor = create_engine(url, connect_args={"check_same_thread": False} if es_sqlite else {}, pool_pre_ping=True)
    if es_sqlite:
        @event.listens_for(motor, "connect")
        def _llaves_foraneas(conexion, _):
            conexion.execute("PRAGMA foreign_keys=ON")
    return motor


motor = crear_motor(config.database_url)
SesionLocal = sessionmaker(bind=motor, autoflush=True, expire_on_commit=False)


def obtener_sesion() -> Iterator[Session]:
    """Dependencia de FastAPI: una sesión por petición, con commit al terminar sin errores."""
    sesion = SesionLocal()
    try:
        yield sesion
        sesion.commit()
    except Exception:
        sesion.rollback()
        raise
    finally:
        sesion.close()


def ahora() -> datetime:
    return datetime.now(timezone.utc)
