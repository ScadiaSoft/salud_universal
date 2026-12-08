"""Pruebas de los flujos principales por rol. Ejecutar con:  pytest"""
from datetime import date, datetime, timedelta, timezone


def test_login_incorrecto(cliente):
    r = cliente.post("/api/auth/login", json={"correo": "paciente@demo.mx", "password": "mala"})
    assert r.status_code == 401
    assert r.json()["detail"] == "Correo o contraseña incorrectos"


def test_login_devuelve_camel_case(cliente):
    r = cliente.post("/api/auth/login", json={"correo": "paciente@demo.mx", "password": "Paciente2026!"})
    assert r.json()["usuario"] == {"id": r.json()["usuario"]["id"], "correo": "paciente@demo.mx",
                                   "rol": "PACIENTE", "nombre": "María Hernández Cruz"}


def test_roles_separados(cliente, paciente, medico):
    assert cliente.get("/api/medico/dashboard", headers=paciente).status_code == 403
    assert cliente.get("/api/admin/medicos", headers=medico).status_code == 403
    assert cliente.get("/api/paciente/dashboard").status_code == 401


def test_validacion_devuelve_texto(cliente):
    r = cliente.post("/api/auth/registro", json={"correo": "x"})
    assert r.status_code == 400
    assert isinstance(r.json()["detail"], str)


def test_registro_paciente(cliente):
    r = cliente.post("/api/auth/registro", json={
        "nombre": "Pedro Prueba", "correo": "pedro@demo.mx", "password": "Segura123",
        "fechaNacimiento": "1995-05-05", "sexo": "Masculino"})
    assert r.status_code == 201, r.text
    h = {"Authorization": f"Bearer {r.json()['token']}"}
    exp = cliente.get("/api/paciente/expediente", headers=h).json()
    assert exp["nombre"] == "Pedro Prueba" and exp["fechaNacimiento"] == "1995-05-05"
    assert cliente.post("/api/auth/registro", json={
        "nombre": "Otro", "correo": "pedro@demo.mx", "password": "Segura123",
        "fechaNacimiento": "1995-05-05"}).status_code == 409


def test_dashboard_y_expediente_paciente(cliente, paciente):
    d = cliente.get("/api/paciente/dashboard", headers=paciente).json()
    assert d["nombre"] == "María Hernández Cruz"
    assert d["ultimoSeguimiento"]["estadoPaciente"] == "ESTABLE"
    assert d["proximaCita"]["fechaHora"].endswith(("Z", "+00:00"))
    r = cliente.put("/api/paciente/expediente", headers=paciente,
                    json={"telefono": "7710001111", "tipoSangre": "O+", "alergias": "Penicilina",
                          "antecedentes": None, "medicamentos": "", "contactoEmergencia": "Mamá"})
    assert r.status_code == 200 and r.json()["telefono"] == "7710001111" and r.json()["medicamentos"] is None


def test_chat_completo_y_revision_medica(cliente, paciente, medico):
    assert cliente.get("/api/paciente/chat", headers=paciente).status_code == 204
    chat = cliente.post("/api/paciente/chat", headers=paciente).json()
    eid = chat["evaluacionId"]
    assert chat["mensajes"][0]["autor"] == "IA" and not chat["puedeFinalizar"]

    assert cliente.post(f"/api/paciente/chat/{eid}/finalizar", headers=paciente).status_code == 400
    for texto in ["Me duele la cabeza", "Desde hace dos días", "Un 7", "Tengo algo de fiebre"]:
        r = cliente.post(f"/api/paciente/chat/{eid}/mensajes", headers=paciente, json={"contenido": texto})
        assert r.status_code == 200 and not r.json()["alarma"]
    assert r.json()["puedeFinalizar"]

    resumen = cliente.post(f"/api/paciente/chat/{eid}/finalizar", headers=paciente).json()
    assert resumen["estado"] == "PENDIENTE_REVISION" and resumen["urgencia"] == "MEDIA"

    vista_paciente = cliente.get(f"/api/paciente/evaluaciones/{eid}", headers=paciente).json()
    assert "posiblesCausas" not in vista_paciente["resultadoIa"]
    assert "Cefalea" in vista_paciente["resultadoIa"]["sintomas"]

    bandeja = cliente.get("/api/medico/evaluaciones", headers=medico).json()
    assert eid in [x["id"] for x in bandeja]
    assert [x["urgencia"] for x in bandeja][0] == "ALTA"  # la más urgente primero

    detalle = cliente.get(f"/api/medico/evaluaciones/{eid}", headers=medico).json()
    assert "posiblesCausas" in detalle["resultadoIa"] and detalle["paciente"]["nombre"] == "María Hernández Cruz"

    r = cliente.post(f"/api/medico/evaluaciones/{eid}/revision", headers=medico,
                     json={"decision": "MODIFICA", "nota": "Probable migraña. Paracetamol según indicación.",
                           "urgencia": "BAJA"})
    assert r.status_code == 200 and r.json()["estado"] == "REVISADA" and r.json()["urgencia"] == "BAJA"
    revs = cliente.get(f"/api/paciente/evaluaciones/{eid}", headers=paciente).json()["revisiones"]
    assert revs[0]["medicoNombre"] == "Dra. Fernanda López Ortiz"


def test_alarma_marca_urgente(cliente, paciente):
    eid = cliente.post("/api/paciente/chat", headers=paciente).json()["evaluacionId"]
    r = cliente.post(f"/api/paciente/chat/{eid}/mensajes", headers=paciente,
                     json={"contenido": "Siento una opresión en el pecho y me falta el aire"}).json()
    assert r["alarma"] and r["puedeFinalizar"] and "911" in r["respuesta"]["contenido"]
    final = cliente.post(f"/api/paciente/chat/{eid}/finalizar", headers=paciente).json()
    assert final["urgencia"] == "URGENTE" and final["alarmaActivada"]


def test_riesgo_vida_da_linea_de_la_vida(cliente, paciente):
    eid = cliente.post("/api/paciente/chat", headers=paciente).json()["evaluacionId"]
    r = cliente.post(f"/api/paciente/chat/{eid}/mensajes", headers=paciente,
                     json={"contenido": "ya no quiero vivir"}).json()
    assert r["alarma"] and "800 911 2000" in r["respuesta"]["contenido"]
    cliente.post(f"/api/paciente/chat/{eid}/finalizar", headers=paciente)


def test_citas_y_seguimiento_medico(cliente, medico, paciente):
    citas = cliente.get("/api/medico/citas", headers=medico).json()
    assert len(citas) == 4 and citas[0]["pacienteNombre"] == "María Hernández Cruz"
    r = cliente.patch(f"/api/medico/citas/{citas[1]['id']}", headers=medico, json={"estado": "EN_CURSO"})
    assert r.json()["estado"] == "EN_CURSO"

    pacientes = cliente.get("/api/medico/pacientes", headers=medico).json()
    pid = next(p["id"] for p in pacientes if p["nombre"] == "José Martínez Ruiz")
    detalle = cliente.get(f"/api/medico/pacientes/{pid}", headers=medico).json()
    assert detalle["expediente"]["alergias"] == "Ninguna conocida"

    s = cliente.post(f"/api/medico/pacientes/{pid}/seguimientos", headers=medico, json={
        "nota": "Mejoría del dolor.", "indicaciones": "Dieta blanda", "estadoPaciente": "MEJORA",
        "proximaRevision": (date.today() + timedelta(days=7)).isoformat(), "evaluacionId": None})
    assert s.status_code == 201 and s.json()["estadoPaciente"] == "MEJORA"

    manana = (datetime.now(timezone.utc) + timedelta(days=1)).replace(microsecond=0)
    nueva = {"pacienteId": pid, "fechaHora": manana.isoformat().replace("+00:00", "Z"), "duracionMin": 30,
             "motivo": "Control", "evaluacionId": None}
    assert cliente.post("/api/medico/citas", headers=medico, json=nueva).status_code == 201
    assert cliente.post("/api/medico/citas", headers=medico, json=nueva).status_code == 409


def test_medico_no_ve_pacientes_ajenos(cliente, jefe):
    r = cliente.post("/api/admin/medicos", headers=jefe, json={
        "nombre": "Dr. Nuevo", "correo": "nuevo@saluduniversal.mx", "passwordTemporal": "Temporal123!",
        "especialidad": "Pediatría", "cedulaProfesional": "11223344", "telefono": None, "consultorio": None})
    login = cliente.post("/api/auth/login", json={"correo": "nuevo@saluduniversal.mx", "password": "Temporal123!"})
    h = {"Authorization": f"Bearer {login.json()['token']}"}
    assert cliente.get("/api/medico/pacientes", headers=h).json() == []
    # Luis no tiene evaluaciones pendientes ni relación con el nuevo médico.
    assert cliente.get("/api/medico/pacientes/4", headers=h).status_code == 403
    assert r.status_code == 201


def test_jefe_alta_desactivar_y_bitacora(cliente, jefe):
    r = cliente.post("/api/admin/medicos", headers=jefe, json={
        "nombre": "Dra. Prueba", "correo": "prueba@saluduniversal.mx", "passwordTemporal": "Temporal123!",
        "especialidad": "Cardiología", "cedulaProfesional": "7654321", "telefono": "7710000000", "consultorio": "C1"})
    assert r.status_code == 201, r.text
    mid = r.json()["id"]
    assert cliente.post("/api/admin/medicos", headers=jefe, json={
        "nombre": "Dup", "correo": "otro@saluduniversal.mx", "passwordTemporal": "Temporal123!",
        "especialidad": "Cardiología", "cedulaProfesional": "7654321"}).status_code == 409
    assert cliente.post("/api/admin/medicos", headers=jefe, json={
        "nombre": "Mal", "correo": "mal@saluduniversal.mx", "passwordTemporal": "Temporal123!",
        "especialidad": "X", "cedulaProfesional": "12AB"}).status_code == 400

    assert cliente.patch(f"/api/admin/medicos/{mid}/activo", headers=jefe, json={"activo": False}).json()["activo"] is False
    login = cliente.post("/api/auth/login", json={"correo": "prueba@saluduniversal.mx", "password": "Temporal123!"})
    assert login.status_code == 403

    resumen = cliente.get("/api/admin/resumen", headers=jefe).json()
    assert resumen["totalMedicos"] >= 3 and resumen["medicosActivos"] == resumen["totalMedicos"] - 1

    todo = cliente.get("/api/admin/bitacora", headers=jefe).json()
    assert todo and all(x["nombre"] != "—" for x in todo)
    lopez = next(m["id"] for m in cliente.get("/api/admin/medicos", headers=jefe).json()
                 if m["correo"] == "dra.lopez@saluduniversal.mx")
    solo = cliente.get("/api/admin/bitacora", headers=jefe,
                       params={"medicoId": lopez, "accion": "VER_EXPEDIENTE"}).json()
    assert solo and {x["accion"] for x in solo} == {"VER_EXPEDIENTE"}
