"""/api/auth — inicio de sesión y registro de pacientes."""
from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from .. import auditoria
from .. import esquemas as e
from ..db import ahora, obtener_sesion
from ..modelos import Paciente, Rol, Usuario
from ..seguridad import generar_token, hash_password, usuario_actual, verificar_password

router = APIRouter(prefix="/api/auth", tags=["Autenticación"])


def _respuesta(u: Usuario) -> e.AuthResponse:
    return e.AuthResponse(token=generar_token(u), usuario=e.UsuarioDto.model_validate(u))


@router.post("/login", response_model=e.AuthResponse)
def login(req: e.LoginRequest, sesion: Session = Depends(obtener_sesion)):
    u = sesion.scalar(select(Usuario).where(func.lower(Usuario.correo) == req.correo.strip().lower()))
    if u is None or not verificar_password(req.password, u.password_hash):
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, "Correo o contraseña incorrectos")
    if not u.activo:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Tu cuenta está desactivada. Contacta al jefe de departamento.")
    u.ultimo_acceso = ahora()
    auditoria.registrar(sesion, u.id, auditoria.INICIO_SESION, "USUARIO", u.id)
    sesion.commit()
    return _respuesta(u)


@router.post("/registro", response_model=e.AuthResponse, status_code=status.HTTP_201_CREATED)
def registro(req: e.RegistroPacienteRequest, sesion: Session = Depends(obtener_sesion)):
    correo = req.correo.strip().lower()
    if sesion.scalar(select(Usuario.id).where(func.lower(Usuario.correo) == correo)):
        raise HTTPException(status.HTTP_409_CONFLICT, "Ya existe una cuenta con ese correo")
    u = Usuario(correo=correo, password_hash=hash_password(req.password), rol=Rol.PACIENTE,
                nombre=req.nombre.strip(), ultimo_acceso=ahora())
    sesion.add(u)
    sesion.flush()
    p = Paciente(usuario_id=u.id, nombre=u.nombre, fecha_nacimiento=req.fecha_nacimiento, sexo=req.sexo,
                 es_ficticio=False)
    sesion.add(p)
    sesion.flush()
    auditoria.registrar(sesion, u.id, auditoria.REGISTRO_PACIENTE, "PACIENTE", p.id)
    sesion.commit()
    return _respuesta(u)


@router.get("/yo", response_model=e.UsuarioDto)
def yo(usuario: Usuario = Depends(usuario_actual)):
    return e.UsuarioDto.model_validate(usuario)
