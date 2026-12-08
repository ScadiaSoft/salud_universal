"""Contraseñas (bcrypt), tokens JWT y control de acceso por rol."""
from __future__ import annotations

from datetime import timedelta

import bcrypt
import jwt
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from .config import config
from .db import ahora, obtener_sesion
from .modelos import Rol, Usuario

ALGORITMO = "HS256"
_bearer = HTTPBearer(auto_error=False)


def hash_password(password: str) -> str:
    return bcrypt.hashpw(password.encode(), bcrypt.gensalt()).decode()


def verificar_password(password: str, hash_guardado: str) -> bool:
    try:
        return bcrypt.checkpw(password.encode(), hash_guardado.encode())
    except ValueError:
        return False


def generar_token(u: Usuario) -> str:
    momento = ahora()
    datos = {
        "iss": "salud-universal",
        "sub": str(u.id),
        "rol": u.rol.value,
        "nombre": u.nombre or "",
        "iat": momento,
        "exp": momento + timedelta(hours=config.jwt_horas),
    }
    return jwt.encode(datos, config.jwt_secret, algorithm=ALGORITMO)


def usuario_actual(
    credenciales: HTTPAuthorizationCredentials | None = Depends(_bearer),
    sesion: Session = Depends(obtener_sesion),
) -> Usuario:
    no_autorizado = HTTPException(status.HTTP_401_UNAUTHORIZED, "Inicia sesión para continuar.",
                                  headers={"WWW-Authenticate": "Bearer"})
    if credenciales is None:
        raise no_autorizado
    try:
        datos = jwt.decode(credenciales.credentials, config.jwt_secret, algorithms=[ALGORITMO])
    except jwt.PyJWTError:
        raise no_autorizado
    usuario = sesion.get(Usuario, int(datos["sub"]))
    if usuario is None or not usuario.activo:
        raise no_autorizado
    return usuario


def requiere_rol(rol: Rol):
    """Dependencia que deja pasar solo al rol indicado."""

    def _verificar(usuario: Usuario = Depends(usuario_actual)) -> Usuario:
        if usuario.rol != rol:
            raise HTTPException(status.HTTP_403_FORBIDDEN, "No tienes permiso para esta acción.")
        return usuario

    return _verificar
