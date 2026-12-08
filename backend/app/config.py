"""Configuración leída de variables de entorno (o de un archivo .env en la carpeta backend)."""
from __future__ import annotations

import os
from dataclasses import dataclass, field
from pathlib import Path
from zoneinfo import ZoneInfo

from dotenv import load_dotenv

CARPETA_BACKEND = Path(__file__).resolve().parent.parent
load_dotenv(CARPETA_BACKEND / ".env")


def _bool(nombre: str, defecto: bool) -> bool:
    valor = os.getenv(nombre)
    return defecto if valor is None else valor.strip().lower() in ("1", "true", "si", "sí", "yes")


@dataclass(frozen=True)
class Config:
    database_url: str = os.getenv("DATABASE_URL", f"sqlite:///{CARPETA_BACKEND / 'salud_universal.db'}")
    jwt_secret: str = os.getenv("JWT_SECRET", "solo-para-desarrollo-cambiar-por-una-cadena-larga-de-32+")
    jwt_horas: int = int(os.getenv("JWT_HORAS", "8"))
    zona_horaria: str = os.getenv("ZONA_HORARIA", "America/Mexico_City")
    seed_demo: bool = _bool("SEED_DEMO", True)
    anthropic_api_key: str = os.getenv("ANTHROPIC_API_KEY", "")
    ia_modelo: str = os.getenv("IA_MODELO", "claude-sonnet-5-5")
    cors_origenes: list[str] = field(
        default_factory=lambda: [o.strip() for o in os.getenv("CORS_ORIGENES", "http://localhost:4200").split(",") if o.strip()]
    )
    puerto: int = int(os.getenv("PUERTO", "8080"))

    @property
    def zona(self) -> ZoneInfo:
        return ZoneInfo(self.zona_horaria)

    @property
    def ia_habilitada(self) -> bool:
        return bool(self.anthropic_api_key.strip())


config = Config()

if len(config.jwt_secret.encode()) < 32:
    raise RuntimeError("JWT_SECRET debe tener al menos 32 caracteres")
