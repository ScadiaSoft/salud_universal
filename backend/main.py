r"""
SALUD UNIVERSAL — API en Python
================================

Preparación (una sola vez, en cmd de Windows, NO en la consola de Spyder):
    cd C:\salud_universal\backend
    py -m venv .venv
    .venv\Scripts\activate
    pip install -r requirements.txt spyder-kernels

Conectar Spyder al entorno:
    Herramientas > Preferencias > Intérprete de Python > Intérprete seleccionado:
    C:\salud_universal\backend\.venv\Scripts\python.exe   (luego reinicia el kernel)

Correr la API: abre este archivo en Spyder y presiona F5.
La API queda en http://localhost:8080 y su documentación en http://localhost:8080/docs

Para detenerla: reinicia el kernel de la consola (Consoles > Restart kernel) o cierra la consola.

También se puede correr desde cmd con el entorno activado:  python main.py
"""
import asyncio
import os
import socket
import sys
import threading

# Permite ejecutar el archivo desde cualquier directorio de trabajo (por ejemplo, desde Spyder).
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import uvicorn  # noqa: E402

from app.config import config  # noqa: E402
from app.principal import app  # noqa: E402


def _hay_bucle_activo() -> bool:
    """Spyder y Jupyter ya tienen un bucle asyncio corriendo; ahí el servidor debe ir en otro hilo."""
    try:
        asyncio.get_running_loop()
        return True
    except RuntimeError:
        return False


def _puerto_ocupado(puerto: int) -> bool:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        return s.connect_ex(("127.0.0.1", puerto)) == 0


def iniciar(puerto: int = config.puerto) -> None:
    if _puerto_ocupado(puerto):
        print(f"El puerto {puerto} ya está en uso: probablemente la API ya está corriendo en http://localhost:{puerto}")
        print("Si quieres reiniciarla, reinicia el kernel de la consola y vuelve a ejecutar este archivo.")
        return
    servidor = uvicorn.Server(uvicorn.Config(app, host="127.0.0.1", port=puerto, log_level="info"))
    if _hay_bucle_activo():
        hilo = threading.Thread(target=servidor.run, name="salud-universal-api", daemon=True)
        hilo.start()
        print(f"API corriendo en http://localhost:{puerto}  (documentación: http://localhost:{puerto}/docs)")
        print("Para detenerla, reinicia el kernel de la consola.")
    else:
        servidor.run()


if __name__ == "__main__":
    iniciar()
