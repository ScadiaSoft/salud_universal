"""Usuarios y pacientes FICTICIOS para desarrollo. Se cargan solo si la base está vacía y SEED_DEMO=true."""
from __future__ import annotations

import logging
from datetime import date, datetime, time, timedelta

from sqlalchemy import func, select
from sqlalchemy.orm import Session

from . import auditoria
from .config import config
from .db import ahora
from .modelos import (
    AutorMensaje, Cita, DecisionRevision, EstadoCita, EstadoEvaluacion, EstadoPaciente, Evaluacion, Medico,
    MensajeChat, Paciente, RevisionMedica, Rol, Seguimiento, Urgencia, Usuario,
)
from .seguridad import hash_password

log = logging.getLogger(__name__)

CUENTAS = """
==== DATOS DEMO (ficticios) cargados ====
Jefe de departamento: jefe@saluduniversal.mx / Jefe2026!
Médico:               dra.lopez@saluduniversal.mx / Medico2026!
Médico:               dr.ramirez@saluduniversal.mx / Medico2026!
Paciente:             paciente@demo.mx / Paciente2026!
Desactiva con SEED_DEMO=false antes de usar datos reales.
========================================="""


def cargar(sesion: Session) -> bool:
    if sesion.scalar(select(func.count()).select_from(Usuario)) > 0:
        return False

    def usuario(correo, password, rol, nombre):
        u = Usuario(correo=correo, password_hash=hash_password(password), rol=rol, nombre=nombre)
        sesion.add(u)
        sesion.flush()
        return u

    def medico(correo, nombre, especialidad, cedula, consultorio):
        u = usuario(correo, "Medico2026!", Rol.MEDICO, nombre)
        m = Medico(usuario_id=u.id, nombre=nombre, especialidad=especialidad, cedula_profesional=cedula,
                   consultorio=consultorio, telefono="7710000000")
        sesion.add(m)
        sesion.flush()
        return m

    def paciente(u, nombre, nacimiento, sexo, antecedentes, alergias, medicamentos, sangre):
        p = Paciente(usuario_id=u.id if u else None, nombre=nombre, fecha_nacimiento=nacimiento, sexo=sexo,
                     antecedentes=antecedentes, alergias=alergias, medicamentos=medicamentos, tipo_sangre=sangre,
                     telefono="7711234567", contacto_emergencia="Familiar · 7719876543", es_ficticio=True)
        sesion.add(p)
        sesion.flush()
        return p

    hoy = ahora().astimezone(config.zona).date()

    def cita(p, m, dia, hora, minuto, motivo, estado):
        sesion.add(Cita(paciente_id=p.id, medico_id=m.id, motivo=motivo, estado=estado, duracion_min=30,
                        fecha_hora=datetime.combine(dia, time(hora, minuto), tzinfo=config.zona)))

    preguntas = [
        "Hola, soy el asistente de Salud Universal. ¿Qué molestia o síntoma te trae hoy?",
        "Gracias. ¿Desde cuándo tienes estas molestias? ¿Empezaron de golpe o poco a poco?",
        "Del 1 al 10, ¿qué tan intensa es la molestia ahora?",
        "¿Has notado otros síntomas, como fiebre, náuseas, vómito, mareo o tos?",
    ]

    def evaluacion(p, urgencia, motivo, resultado, respuestas):
        ev = Evaluacion(paciente_id=p.id, motivo=motivo, urgencia=urgencia, estado=EstadoEvaluacion.PENDIENTE_REVISION,
                        resultado_ia={**resultado, "urgencia": urgencia.value, "motor": "reglas",
                                      "generadoEn": ahora().isoformat()},
                        creado_en=ahora() - timedelta(hours=2), finalizado_en=ahora() - timedelta(hours=1))
        sesion.add(ev)
        sesion.flush()
        for i, r in enumerate(respuestas):
            sesion.add(MensajeChat(evaluacion_id=ev.id, autor=AutorMensaje.IA, contenido=preguntas[min(i, 3)]))
            sesion.add(MensajeChat(evaluacion_id=ev.id, autor=AutorMensaje.PACIENTE, contenido=r))
        sesion.add(MensajeChat(evaluacion_id=ev.id, autor=AutorMensaje.IA, contenido="Gracias, un médico revisará tu caso."))
        sesion.flush()
        return ev

    jefe = usuario("jefe@saluduniversal.mx", "Jefe2026!", Rol.ADMIN, "Dr. Ricardo Salinas (Jefe de departamento)")
    lopez = medico("dra.lopez@saluduniversal.mx", "Dra. Fernanda López Ortiz", "Medicina general", "12345678", "Consultorio 3")
    ramirez = medico("dr.ramirez@saluduniversal.mx", "Dr. Andrés Ramírez Soto", "Medicina interna", "87654321", "Consultorio 5")

    u_maria = usuario("paciente@demo.mx", "Paciente2026!", Rol.PACIENTE, "María Hernández Cruz")
    maria = paciente(u_maria, "María Hernández Cruz", date(1990, 4, 12), "Femenino",
                     "Hipotiroidismo diagnosticado en 2019.", "Penicilina", "Levotiroxina 50 mcg cada 24 h", "O+")
    jose = paciente(None, "José Martínez Ruiz", date(1968, 9, 3), "Masculino",
                    "Hipertensión arterial, diabetes tipo 2.", "Ninguna conocida", "Metformina, losartán", "A+")
    ana = paciente(None, "Ana Sofía Torres Medina", date(2001, 1, 22), "Femenino", None, "Ninguna conocida", None, "B+")
    luis = paciente(None, "Luis Gómez Pérez", date(1982, 6, 30), "Masculino",
                    "Asma leve intermitente.", "Ácido acetilsalicílico", "Salbutamol en caso necesario", "O-")

    cita(maria, lopez, hoy, 9, 0, "Seguimiento de hipotiroidismo", EstadoCita.ATENDIDA)
    cita(jose, lopez, hoy, 10, 30, "Dolor abdominal y fiebre", EstadoCita.PROGRAMADA)
    cita(ana, lopez, hoy, 12, 0, "Cefalea recurrente", EstadoCita.PROGRAMADA)
    cita(luis, lopez, hoy, 16, 0, "Control de asma", EstadoCita.PROGRAMADA)
    cita(luis, ramirez, hoy, 11, 0, "Revisión general", EstadoCita.PROGRAMADA)
    cita(maria, lopez, hoy + timedelta(days=14), 9, 30, "Revisión de laboratorios", EstadoCita.PROGRAMADA)

    evaluacion(jose, Urgencia.ALTA, "Dolor de estómago desde ayer y calentura", {
        "resumen": "Paciente masculino de 58 años con DM2 e HTA. Dolor abdominal en fosa iliaca derecha de 24 h, "
                   "intensidad 8/10, fiebre de 38.5 °C y náuseas. Sin evacuaciones desde ayer.",
        "sintomas": ["Dolor abdominal", "Fiebre", "Náuseas"],
        "posiblesCausas": ["Apendicitis aguda", "Gastroenteritis", "Infección de vías urinarias"],
        "recomendaciones": ["No comer ni beber hasta ser valorado.", "No tomar analgésicos sin indicación médica."],
        "signosAlarma": ["Dolor que aumenta o se generaliza", "Vómito persistente", "Fiebre mayor a 39 °C"],
        "especialidadSugerida": "Cirugía general",
    }, ["Me duele mucho el estómago del lado derecho y tengo calentura", "Desde ayer en la tarde, empezó poco a poco",
        "Como un 8", "Tengo náuseas y no he ido al baño desde ayer"])
    evaluacion(ana, Urgencia.MEDIA, "Dolor de cabeza frecuente", {
        "resumen": "Paciente femenina de 25 años con cefalea pulsátil hemicraneal de 3 días, intensidad 6/10, "
                   "con fotofobia. Sin fiebre ni déficit neurológico referido.",
        "sintomas": ["Cefalea", "Fotofobia"],
        "posiblesCausas": ["Migraña sin aura", "Cefalea tensional"],
        "recomendaciones": ["Descansa en un lugar oscuro y silencioso.", "Mantente hidratada."],
        "signosAlarma": ["Dolor de cabeza súbito e intenso", "Rigidez de cuello", "Confusión o debilidad"],
        "especialidadSugerida": "Medicina general",
    }, ["Me duele la cabeza casi todos los días", "Desde hace 3 días", "Un 6", "Me molesta mucho la luz"])
    ev_maria = evaluacion(maria, Urgencia.BAJA, "Cansancio y caída de cabello", {
        "resumen": "Paciente femenina de 36 años con hipotiroidismo en tratamiento. Refiere fatiga y caída de "
                   "cabello de 1 mes. Intensidad 3/10.",
        "sintomas": ["Fatiga", "Caída de cabello"],
        "posiblesCausas": ["Ajuste de dosis de levotiroxina", "Anemia ferropénica"],
        "recomendaciones": ["Continúa con tu tratamiento como está indicado.", "Duerme al menos 7 horas."],
        "signosAlarma": ["Palpitaciones", "Desmayo"],
        "especialidadSugerida": "Endocrinología",
    }, ["Me siento muy cansada y se me cae el cabello", "Desde hace un mes", "Un 3", "No, nada más eso"])
    ev_maria.estado = EstadoEvaluacion.REVISADA
    ev_maria.medico_id = lopez.id

    sesion.add(RevisionMedica(evaluacion_id=ev_maria.id, medico_id=lopez.usuario_id, decision=DecisionRevision.CONFIRMA,
                              nota="Coincido con la evaluación. Solicito perfil tiroideo y biometría hemática; "
                                   "revisaremos en consulta."))
    sesion.add(Seguimiento(paciente_id=maria.id, medico_id=lopez.id, evaluacion_id=ev_maria.id,
                           nota="Consulta de control. Paciente estable, sin datos de alarma. Se toman muestras de laboratorio.",
                           indicaciones="Continuar levotiroxina 50 mcg en ayunas. Acudir con resultados en 2 semanas.",
                           estado_paciente=EstadoPaciente.ESTABLE, proxima_revision=hoy + timedelta(days=14)))

    auditoria.registrar(sesion, lopez.usuario_id, auditoria.INICIO_SESION, "USUARIO", lopez.usuario_id)
    auditoria.registrar(sesion, lopez.usuario_id, auditoria.REVISAR_EVALUACION, "EVALUACION", ev_maria.id,
                        "CONFIRMA · María Hernández Cruz")
    auditoria.registrar(sesion, lopez.usuario_id, auditoria.REGISTRAR_SEGUIMIENTO, "PACIENTE", maria.id, "María Hernández Cruz")
    auditoria.registrar(sesion, ramirez.usuario_id, auditoria.INICIO_SESION, "USUARIO", ramirez.usuario_id)
    auditoria.registrar(sesion, jefe.id, auditoria.ALTA_MEDICO, "MEDICO", lopez.id, lopez.nombre)
    auditoria.registrar(sesion, jefe.id, auditoria.ALTA_MEDICO, "MEDICO", ramirez.id, ramirez.nombre)
    sesion.commit()
    log.warning(CUENTAS)
    return True
