# salud_universal

Plataforma de pre-evaluación médica con IA y seguimiento de pacientes.
Web primero (Angular 21 + Material), después app móvil. **Backend en Python (FastAPI)**, pensado para trabajarse en Spyder.

> La primera versión del backend (Java / Spring Boot) se conserva en la rama `java-springboot`.

## Roles y pantallas

| Rol | Pantallas |
|---|---|
| Paciente | Inicio de sesión / registro · Dashboard · Expediente médico digital · Asistente (chatbot) · Resultados y seguimiento |
| Médico | Inicio de sesión · Dashboard · Citas del día · Evaluaciones de la IA (confirmar / modificar / descartar) · Seguimiento de pacientes |
| Jefe de departamento (`ADMIN`) | Inicio de sesión · Alta y activación de médicos · Bitácora de médicos (con exportación CSV) |

## Estructura

```
backend/            API en Python
  main.py           ← se abre en Spyder y se ejecuta con F5
  app/
    principal.py    aplicación FastAPI (une todo)
    modelos.py      tablas de la base de datos (SQLAlchemy)
    esquemas.py     datos que entran y salen de la API (Pydantic)
    seguridad.py    contraseñas, tokens JWT y permisos por rol
    rutas/          endpoints: auth, paciente, medico, admin
    ia/             asistente: alarmas, motor de reglas y Claude
    datos_demo.py   usuarios y pacientes ficticios de prueba
  tests/            pruebas automáticas (pytest)
frontend/           pantallas en Angular
```

## Cómo correrlo

### 1. Backend (Python)

Requisitos: Python 3.10 o superior instalado en Windows (python.org). El Python interno de Spyder no sirve para instalar paquetes.

**Preparación, una sola vez, en cmd** (Windows + R → `cmd`; no en la consola de Spyder):

```bat
cd C:\salud_universal\backend
py -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt spyder-kernels
python -m pytest
```

`pytest` debe terminar con `12 passed`.

**Conectar Spyder al entorno:** Herramientas → Preferencias → Intérprete de Python → *Intérprete seleccionado* → `C:\salud_universal\backend\.venv\Scripts\python.exe`. Aplicar y reiniciar el kernel; la barra inferior debe decir `.venv`.

**Correr la API:** abre `backend/main.py` en Spyder y presiona **F5**. Para detenerla, reinicia el kernel de la consola.
También desde cmd con el entorno activado: `python main.py`.

La API queda en http://localhost:8080 y su documentación interactiva en **http://localhost:8080/docs**, donde se puede probar cada endpoint.

Por defecto usa **SQLite** (crea el archivo `backend/salud_universal.db`), así que no hace falta instalar una base de datos. Para usar PostgreSQL: `docker compose up -d` en la raíz y define `DATABASE_URL` en `backend/.env` (ver `.env.ejemplo`).

### 2. Frontend (Angular)

Requisitos: Node 22 o superior.

```bash
cd frontend
npm install
npm start          # http://localhost:4200
```

### Cuentas demo (datos ficticios, se cargan solos la primera vez)

- Paciente: `paciente@demo.mx` / `Paciente2026!`
- Médico: `dra.lopez@saluduniversal.mx` / `Medico2026!`
- Jefe de departamento: `jefe@saluduniversal.mx` / `Jefe2026!`

### Pruebas

```bash
cd backend
pytest
```

## Variables de entorno (`backend/.env`)

Copia `backend/.env.ejemplo` como `backend/.env`.

| Variable | Uso |
|---|---|
| `DATABASE_URL` | Base de datos. Sin definir: SQLite en `backend/salud_universal.db`. |
| `JWT_SECRET` | Clave para firmar los tokens (mínimo 32 caracteres). **Obligatoria en producción.** |
| `ANTHROPIC_API_KEY` | Activa Claude en el asistente. Sin ella, el chat usa un motor de reglas local. |
| `IA_MODELO` | Modelo de Claude (por defecto `claude-sonnet-5-5`). |
| `SEED_DEMO` | `false` para no cargar datos de prueba. |

## Seguridad clínica

- Los signos de alarma (dolor en el pecho, dificultad para respirar, ideación suicida, etc.) se detectan con reglas fijas **antes** de consultar la IA. En esos casos se indica llamar al 911 o a la Línea de la Vida (800 911 2000) y la evaluación se marca como URGENTE.
- El paciente nunca ve los diagnósticos diferenciales de la IA; solo ve las recomendaciones generales y la nota de su médico.
- El médico solo puede abrir los expedientes de pacientes con los que tiene relación clínica (o que tienen una evaluación pendiente). Cada consulta queda en la bitácora.
