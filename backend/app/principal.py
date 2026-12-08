"""Aplicación FastAPI: une las rutas, crea las tablas y carga los datos demo al arrancar."""
from __future__ import annotations

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from . import datos_demo
from .config import config
from .db import Base, SesionLocal, motor
from .rutas import admin, auth, medico, paciente

logging.basicConfig(level=logging.INFO, format="%(levelname)s %(name)s: %(message)s")
log = logging.getLogger("salud_universal")


def preparar_base() -> None:
    """Crea las tablas que falten y, si está activado, carga los datos de prueba."""
    Base.metadata.create_all(motor)
    if config.seed_demo:
        with SesionLocal() as sesion:
            datos_demo.cargar(sesion)


@asynccontextmanager
async def ciclo_de_vida(_: FastAPI):
    preparar_base()
    log.info("IA: %s", f"Claude ({config.ia_modelo})" if config.ia_habilitada else "motor de reglas local")
    yield


app = FastAPI(
    title="Salud Universal API",
    description="Pre-evaluación médica con IA y seguimiento de pacientes.",
    version="2.0.0",
    lifespan=ciclo_de_vida,
)

app.add_middleware(
    CORSMiddleware, allow_origins=config.cors_origenes, allow_methods=["*"], allow_headers=["*"],
)


@app.exception_handler(RequestValidationError)
async def datos_invalidos(_: Request, ex: RequestValidationError):
    """Mismo formato que el resto de errores: {"detail": "texto"}, que es lo que muestra el frontend."""
    partes = []
    for err in ex.errors():
        campo = ".".join(str(x) for x in err.get("loc", ())[1:]) or "petición"
        partes.append(f"{campo}: {err.get('msg', 'inválido')}")
    return JSONResponse(status_code=status.HTTP_400_BAD_REQUEST,
                        content={"detail": "Datos inválidos. " + "; ".join(partes)})


@app.exception_handler(Exception)
async def error_inesperado(_: Request, ex: Exception):
    log.exception("Error no controlado", exc_info=ex)
    return JSONResponse(status_code=500, content={"detail": "Ocurrió un error inesperado. Intenta de nuevo."})


@app.get("/actuator/health", include_in_schema=False)
@app.get("/api/salud", tags=["Sistema"])
def salud():
    return {"status": "UP"}


for modulo in (auth, paciente, medico, admin):
    app.include_router(modulo.router)
