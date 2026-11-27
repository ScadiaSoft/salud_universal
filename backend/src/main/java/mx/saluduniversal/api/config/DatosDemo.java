package mx.saluduniversal.api.config;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.ia.ResultadoIa;
import mx.saluduniversal.api.repositorio.*;
import mx.saluduniversal.api.servicio.AuditoriaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Carga usuarios y pacientes FICTICIOS para desarrollo cuando la base está vacía.
 * Se desactiva con {@code app.seed-demo=false} (variable SEED_DEMO=false).
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo", havingValue = "true")
public class DatosDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final MedicoRepository medicos;
    private final EvaluacionRepository evaluaciones;
    private final MensajeChatRepository mensajes;
    private final RevisionMedicaRepository revisiones;
    private final CitaRepository citas;
    private final SeguimientoRepository seguimientos;
    private final AuditoriaService auditoria;
    private final PasswordEncoder encoder;
    private final ObjectMapper json;
    private final ZoneId zona;

    public DatosDemo(UsuarioRepository usuarios, PacienteRepository pacientes, MedicoRepository medicos,
                     EvaluacionRepository evaluaciones, MensajeChatRepository mensajes,
                     RevisionMedicaRepository revisiones, CitaRepository citas, SeguimientoRepository seguimientos,
                     AuditoriaService auditoria, PasswordEncoder encoder, ObjectMapper json, AppProperties props) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.medicos = medicos;
        this.evaluaciones = evaluaciones;
        this.mensajes = mensajes;
        this.revisiones = revisiones;
        this.citas = citas;
        this.seguimientos = seguimientos;
        this.auditoria = auditoria;
        this.encoder = encoder;
        this.json = json;
        this.zona = props.zona();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) return;

        Usuario jefe = usuario("jefe@saluduniversal.mx", "Jefe2026!", Rol.ADMIN, "Dr. Ricardo Salinas (Jefe de departamento)");
        Medico lopez = medico("dra.lopez@saluduniversal.mx", "Dra. Fernanda López Ortiz", "Medicina general", "12345678", "Consultorio 3");
        Medico ramirez = medico("dr.ramirez@saluduniversal.mx", "Dr. Andrés Ramírez Soto", "Medicina interna", "87654321", "Consultorio 5");

        Usuario uMaria = usuario("paciente@demo.mx", "Paciente2026!", Rol.PACIENTE, "María Hernández Cruz");
        Paciente maria = paciente(uMaria, "María Hernández Cruz", LocalDate.of(1990, 4, 12), "Femenino",
                "Hipotiroidismo diagnosticado en 2019.", "Penicilina", "Levotiroxina 50 mcg cada 24 h", "O+");
        Paciente jose = paciente(null, "José Martínez Ruiz", LocalDate.of(1968, 9, 3), "Masculino",
                "Hipertensión arterial, diabetes tipo 2.", "Ninguna conocida", "Metformina, losartán", "A+");
        Paciente ana = paciente(null, "Ana Sofía Torres Medina", LocalDate.of(2001, 1, 22), "Femenino",
                null, "Ninguna conocida", null, "B+");
        Paciente luis = paciente(null, "Luis Gómez Pérez", LocalDate.of(1982, 6, 30), "Masculino",
                "Asma leve intermitente.", "Ácido acetilsalicílico", "Salbutamol en caso necesario", "O-");

        LocalDate hoy = LocalDate.now(zona);
        cita(maria, lopez, hoy, 9, 0, "Seguimiento de hipotiroidismo", EstadoCita.ATENDIDA);
        cita(jose, lopez, hoy, 10, 30, "Dolor abdominal y fiebre", EstadoCita.PROGRAMADA);
        cita(ana, lopez, hoy, 12, 0, "Cefalea recurrente", EstadoCita.PROGRAMADA);
        cita(luis, lopez, hoy, 16, 0, "Control de asma", EstadoCita.PROGRAMADA);
        cita(luis, ramirez, hoy, 11, 0, "Revisión general", EstadoCita.PROGRAMADA);
        cita(maria, lopez, hoy.plusDays(14), 9, 30, "Revisión de laboratorios", EstadoCita.PROGRAMADA);

        Evaluacion eJose = evaluacion(jose, Urgencia.ALTA, "Dolor de estómago desde ayer y calentura",
                new ResultadoIa("ALTA",
                        "Paciente masculino de 58 años con DM2 e HTA. Dolor abdominal en fosa iliaca derecha de 24 h, "
                                + "intensidad 8/10, fiebre de 38.5 °C y náuseas. Sin evacuaciones desde ayer.",
                        List.of("Dolor abdominal", "Fiebre", "Náuseas"),
                        List.of("Apendicitis aguda", "Gastroenteritis", "Infección de vías urinarias"),
                        List.of("No comer ni beber hasta ser valorado.", "No tomar analgésicos sin indicación médica."),
                        List.of("Dolor que aumenta o se generaliza", "Vómito persistente", "Fiebre mayor a 39 °C"),
                        "Cirugía general", "reglas", Instant.now()),
                List.of("Me duele mucho el estómago del lado derecho y tengo calentura",
                        "Desde ayer en la tarde, empezó poco a poco",
                        "Como un 8",
                        "Tengo náuseas y no he ido al baño desde ayer"));
        Evaluacion eAna = evaluacion(ana, Urgencia.MEDIA, "Dolor de cabeza frecuente",
                new ResultadoIa("MEDIA",
                        "Paciente femenina de 25 años con cefalea pulsátil hemicraneal de 3 días, intensidad 6/10, "
                                + "con fotofobia. Sin fiebre ni déficit neurológico referido.",
                        List.of("Cefalea", "Fotofobia"),
                        List.of("Migraña sin aura", "Cefalea tensional"),
                        List.of("Descansa en un lugar oscuro y silencioso.", "Mantente hidratada."),
                        List.of("Dolor de cabeza súbito e intenso", "Rigidez de cuello", "Confusión o debilidad"),
                        "Medicina general", "reglas", Instant.now()),
                List.of("Me duele la cabeza casi todos los días", "Desde hace 3 días", "Un 6",
                        "Me molesta mucho la luz"));
        Evaluacion eMaria = evaluacion(maria, Urgencia.BAJA, "Cansancio y caída de cabello",
                new ResultadoIa("BAJA",
                        "Paciente femenina de 36 años con hipotiroidismo en tratamiento. Refiere fatiga y caída de "
                                + "cabello de 1 mes. Intensidad 3/10.",
                        List.of("Fatiga", "Caída de cabello"),
                        List.of("Ajuste de dosis de levotiroxina", "Anemia ferropénica"),
                        List.of("Continúa con tu tratamiento como está indicado.", "Duerme al menos 7 horas."),
                        List.of("Palpitaciones", "Desmayo"), "Endocrinología", "reglas", Instant.now()),
                List.of("Me siento muy cansada y se me cae el cabello", "Desde hace un mes", "Un 3",
                        "No, nada más eso"));
        eMaria.setEstado(EstadoEvaluacion.REVISADA);
        eMaria.setMedico(lopez);

        RevisionMedica r = new RevisionMedica();
        r.setEvaluacionId(eMaria.getId());
        r.setMedicoUsuarioId(lopez.getUsuario().getId());
        r.setDecision(DecisionRevision.CONFIRMA);
        r.setNota("Coincido con la evaluación. Solicito perfil tiroideo y biometría hemática; revisaremos en consulta.");
        revisiones.save(r);

        Seguimiento s = new Seguimiento();
        s.setPaciente(maria);
        s.setMedico(lopez);
        s.setEvaluacionId(eMaria.getId());
        s.setNota("Consulta de control. Paciente estable, sin datos de alarma. Se toman muestras de laboratorio.");
        s.setIndicaciones("Continuar levotiroxina 50 mcg en ayunas. Acudir con resultados en 2 semanas.");
        s.setEstadoPaciente(EstadoPaciente.ESTABLE);
        s.setProximaRevision(hoy.plusDays(14));
        seguimientos.save(s);

        auditoria.registrar(lopez.getUsuario().getId(), AuditoriaService.INICIO_SESION, "USUARIO", lopez.getUsuario().getId(), null);
        auditoria.registrar(lopez.getUsuario().getId(), AuditoriaService.REVISAR_EVALUACION, "EVALUACION", eMaria.getId(), "CONFIRMA · María Hernández Cruz");
        auditoria.registrar(lopez.getUsuario().getId(), AuditoriaService.REGISTRAR_SEGUIMIENTO, "PACIENTE", maria.getId(), "María Hernández Cruz");
        auditoria.registrar(ramirez.getUsuario().getId(), AuditoriaService.INICIO_SESION, "USUARIO", ramirez.getUsuario().getId(), null);
        auditoria.registrar(jefe.getId(), AuditoriaService.ALTA_MEDICO, "MEDICO", lopez.getId(), lopez.getNombre());
        auditoria.registrar(jefe.getId(), AuditoriaService.ALTA_MEDICO, "MEDICO", ramirez.getId(), ramirez.getNombre());

        log.warn("""

                ==== DATOS DEMO (ficticios) cargados ====
                Jefe de departamento: jefe@saluduniversal.mx / Jefe2026!
                Médico:               dra.lopez@saluduniversal.mx / Medico2026!
                Médico:               dr.ramirez@saluduniversal.mx / Medico2026!
                Paciente:             paciente@demo.mx / Paciente2026!
                Desactiva con SEED_DEMO=false antes de usar datos reales.
                =========================================""");
    }

    private Usuario usuario(String correo, String password, Rol rol, String nombre) {
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setPasswordHash(encoder.encode(password));
        u.setRol(rol);
        u.setNombre(nombre);
        return usuarios.save(u);
    }

    private Medico medico(String correo, String nombre, String especialidad, String cedula, String consultorio) {
        Medico m = new Medico();
        m.setUsuario(usuario(correo, "Medico2026!", Rol.MEDICO, nombre));
        m.setNombre(nombre);
        m.setEspecialidad(especialidad);
        m.setCedulaProfesional(cedula);
        m.setConsultorio(consultorio);
        m.setTelefono("7710000000");
        return medicos.save(m);
    }

    private Paciente paciente(Usuario u, String nombre, LocalDate nacimiento, String sexo, String antecedentes,
                              String alergias, String medicamentos, String sangre) {
        Paciente p = new Paciente();
        p.setUsuario(u);
        p.setNombre(nombre);
        p.setFechaNacimiento(nacimiento);
        p.setSexo(sexo);
        p.setAntecedentes(antecedentes);
        p.setAlergias(alergias);
        p.setMedicamentos(medicamentos);
        p.setTipoSangre(sangre);
        p.setTelefono("7711234567");
        p.setContactoEmergencia("Familiar · 7719876543");
        p.setEsFicticio(true);
        return pacientes.save(p);
    }

    private void cita(Paciente p, Medico m, LocalDate dia, int hora, int minuto, String motivo, EstadoCita estado) {
        Cita c = new Cita();
        c.setPaciente(p);
        c.setMedico(m);
        c.setFechaHora(dia.atTime(LocalTime.of(hora, minuto)).atZone(zona).toInstant());
        c.setDuracionMin(30);
        c.setMotivo(motivo);
        c.setEstado(estado);
        citas.save(c);
    }

    private Evaluacion evaluacion(Paciente p, Urgencia urgencia, String motivo, ResultadoIa resultado,
                                  List<String> respuestas) {
        Evaluacion e = new Evaluacion();
        e.setPaciente(p);
        e.setMotivo(motivo);
        e.setUrgencia(urgencia);
        e.setEstado(EstadoEvaluacion.PENDIENTE_REVISION);
        e.setResultadoIa(json.writeValueAsString(resultado));
        e.setCreadoEn(Instant.now().minus(2, ChronoUnit.HOURS));
        e.setFinalizadoEn(Instant.now().minus(1, ChronoUnit.HOURS));
        evaluaciones.save(e);

        List<String> preguntas = List.of(
                "Hola, soy el asistente de Salud Universal. ¿Qué molestia o síntoma te trae hoy?",
                "Gracias. ¿Desde cuándo tienes estas molestias? ¿Empezaron de golpe o poco a poco?",
                "Del 1 al 10, ¿qué tan intensa es la molestia ahora?",
                "¿Has notado otros síntomas, como fiebre, náuseas, vómito, mareo o tos?");
        for (int i = 0; i < respuestas.size(); i++) {
            mensaje(e.getId(), AutorMensaje.IA, preguntas.get(Math.min(i, preguntas.size() - 1)));
            mensaje(e.getId(), AutorMensaje.PACIENTE, respuestas.get(i));
        }
        mensaje(e.getId(), AutorMensaje.IA, "Gracias, un médico revisará tu caso.");
        return e;
    }

    private void mensaje(Long evaluacionId, AutorMensaje autor, String contenido) {
        MensajeChat m = new MensajeChat();
        m.setEvaluacionId(evaluacionId);
        m.setAutor(autor);
        m.setContenido(contenido);
        mensajes.save(m);
    }
}
