# salud_universal

Plataforma de pre-evaluación médica con IA y seguimiento de pacientes.
Web primero (Angular 21 + Material), después app móvil. Backend Spring Boot 4 + PostgreSQL.

## Roles y pantallas

| Rol | Pantallas |
|---|---|
| Paciente | Inicio de sesión / registro · Dashboard · Expediente médico digital · Asistente (chatbot) · Resultados y seguimiento |
| Médico | Inicio de sesión · Dashboard · Citas del día · Evaluaciones de la IA (confirmar / modificar / descartar) · Seguimiento de pacientes |
| Jefe de departamento (`ADMIN`) | Inicio de sesión · Alta y activación de médicos · Bitácora de médicos (con exportación CSV) |

## Cómo correrlo

```bash
# 1. Base de datos
docker compose up -d

# 2. Backend (http://localhost:8080) — Flyway crea el esquema y carga datos demo ficticios
cd backend
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run

# 3. Frontend (http://localhost:4200) — /api se redirige al backend con proxy.conf.json
cd frontend
npm install
npm start
```

Cuentas demo (solo si `SEED_DEMO=true`, que es el valor por defecto):

- Paciente: `paciente@demo.mx` / `Paciente2026!`
- Médico: `dra.lopez@saluduniversal.mx` / `Medico2026!`
- Jefe de departamento: `jefe@saluduniversal.mx` / `Jefe2026!`

## Variables de entorno

| Variable | Uso |
|---|---|
| `JWT_SECRET` | Clave para firmar los tokens (mínimo 32 caracteres). **Obligatoria en producción.** |
| `ANTHROPIC_API_KEY` | Activa Claude en el asistente. Sin ella, el chat usa un motor de reglas local. |
| `IA_MODELO` | Modelo de Claude (por defecto `claude-sonnet-5-5`). |
| `SEED_DEMO` | `false` para no cargar datos de prueba. |

## Seguridad clínica

- Los signos de alarma (dolor en el pecho, dificultad para respirar, ideación suicida, etc.) se detectan con reglas fijas **antes** de consultar la IA. En esos casos se indica llamar al 911 o a la Línea de la Vida (800 911 2000) y la evaluación se marca como URGENTE.
- El paciente nunca ve los diagnósticos diferenciales de la IA; solo ve las recomendaciones generales y la nota de su médico.
- El médico solo puede abrir los expedientes de pacientes con los que tiene relación clínica (o que tienen una evaluación pendiente). Cada consulta queda en la bitácora.
