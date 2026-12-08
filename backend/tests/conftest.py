import os
import sys
import tempfile
from pathlib import Path

import pytest

# Base de datos temporal, sin IA externa, antes de importar la app.
_tmp = tempfile.mkdtemp()
os.environ["DATABASE_URL"] = f"sqlite:///{Path(_tmp) / 'pruebas.db'}"
os.environ["SEED_DEMO"] = "true"
os.environ["ANTHROPIC_API_KEY"] = ""
sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

from fastapi.testclient import TestClient  # noqa: E402

from app.principal import app  # noqa: E402


@pytest.fixture(scope="session")
def cliente():
    with TestClient(app) as c:
        yield c


def _token(cliente, correo, password):
    r = cliente.post("/api/auth/login", json={"correo": correo, "password": password})
    assert r.status_code == 200, r.text
    return {"Authorization": f"Bearer {r.json()['token']}"}


@pytest.fixture(scope="session")
def paciente(cliente):
    return _token(cliente, "paciente@demo.mx", "Paciente2026!")


@pytest.fixture(scope="session")
def medico(cliente):
    return _token(cliente, "dra.lopez@saluduniversal.mx", "Medico2026!")


@pytest.fixture(scope="session")
def jefe(cliente):
    return _token(cliente, "jefe@saluduniversal.mx", "Jefe2026!")
