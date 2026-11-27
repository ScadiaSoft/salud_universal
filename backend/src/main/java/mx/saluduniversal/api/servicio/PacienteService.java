package mx.saluduniversal.api.servicio;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import mx.saluduniversal.api.ia.ContextoPaciente;
import mx.saluduniversal.api.repositorio.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vistas del propio paciente: dashboard, expediente, citas, resultados y seguimiento. */
@Service
public class PacienteService {

    private final PacienteRepository pacientes;
    private final EvaluacionRepository evaluaciones;
    private final MensajeChatRepository mensajes;
    private final RevisionMedicaRepository revisiones;
    private final CitaRepository citas;
    private final SeguimientoRepository seguimientos;
    private final MedicoRepository medicos;
    private final AuditoriaService auditoria;
    private final Mapeo map;

    public PacienteService(PacienteRepository pacientes, EvaluacionRepository evaluaciones,
                           MensajeChatRepository mensajes, RevisionMedicaRepository revisiones,
                           CitaRepository citas, SeguimientoRepository seguimientos, MedicoRepository medicos,
                           AuditoriaService auditoria, Mapeo map) {
        this.pacientes = pacientes;
        this.evaluaciones = evaluaciones;
        this.mensajes = mensajes;
        this.revisiones = revisiones;
        this.citas = citas;
        this.seguimientos = seguimientos;
        this.medicos = medicos;
        this.auditoria = auditoria;
        this.map = map;
    }

    Paciente delUsuario(Long usuarioId) {
        return pacientes.findByUsuario_Id(usuarioId).orElseThrow(() -> Errores.noEncontrado("Expediente del paciente"));
    }

    ContextoPaciente contexto(Paciente p) {
        String primer = p.getNombre() == null ? "" : p.getNombre().trim().split("\\s+")[0];
        return new ContextoPaciente(primer, map.edad(p.getFechaNacimiento()), p.getSexo(), p.getAntecedentes(),
                p.getAlergias(), p.getMedicamentos());
    }

    @Transactional(readOnly = true)
    public PacienteDashboardDto dashboard(Long usuarioId) {
        Paciente p = delUsuario(usuarioId);
        Instant ahora = Instant.now();
        CitaDto proxima = citas.delPaciente(p.getId()).stream()
                .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA && c.getFechaHora().isAfter(ahora))
                .min(Comparator.comparing(Cita::getFechaHora)).map(map::cita).orElse(null);
        SeguimientoDto ultimo = seguimientos.delPaciente(p.getId()).stream().findFirst()
                .map(map::seguimiento).orElse(null);
        List<Evaluacion> evals = evaluaciones.delPaciente(p.getId());
        List<EvaluacionResumenDto> recientes = evals.stream()
                .filter(e -> e.getEstado() != EstadoEvaluacion.EN_CHAT)
                .limit(3).map(map::evaluacion).toList();
        long enRevision = evals.stream().filter(e -> e.getEstado() == EstadoEvaluacion.PENDIENTE_REVISION).count();
        boolean chatActivo = evals.stream().anyMatch(e -> e.getEstado() == EstadoEvaluacion.EN_CHAT);
        long total = evals.stream().filter(e -> e.getEstado() != EstadoEvaluacion.EN_CHAT).count();
        return new PacienteDashboardDto(p.getNombre(), proxima, ultimo, recientes, total, enRevision, chatActivo);
    }

    @Transactional(readOnly = true)
    public ExpedienteDto expediente(Long usuarioId) {
        return map.expediente(delUsuario(usuarioId));
    }

    @Transactional
    public ExpedienteDto actualizarExpediente(Long usuarioId, ExpedienteUpdate req) {
        Paciente p = delUsuario(usuarioId);
        p.setTelefono(limpio(req.telefono()));
        p.setTipoSangre(limpio(req.tipoSangre()));
        p.setContactoEmergencia(limpio(req.contactoEmergencia()));
        p.setAntecedentes(limpio(req.antecedentes()));
        p.setAlergias(limpio(req.alergias()));
        p.setMedicamentos(limpio(req.medicamentos()));
        auditoria.registrar(usuarioId, AuditoriaService.ACTUALIZAR_EXPEDIENTE, "PACIENTE", p.getId(), null);
        return map.expediente(p);
    }

    @Transactional(readOnly = true)
    public List<CitaDto> citas(Long usuarioId) {
        return citas.delPaciente(delUsuario(usuarioId).getId()).stream().map(map::cita).toList();
    }

    @Transactional(readOnly = true)
    public List<EvaluacionResumenDto> evaluaciones(Long usuarioId) {
        return evaluaciones.delPaciente(delUsuario(usuarioId).getId()).stream()
                .filter(e -> e.getEstado() != EstadoEvaluacion.EN_CHAT)
                .map(map::evaluacion).toList();
    }

    @Transactional(readOnly = true)
    public List<SeguimientoDto> seguimientos(Long usuarioId) {
        return seguimientos.delPaciente(delUsuario(usuarioId).getId()).stream().map(map::seguimiento).toList();
    }

    /** Detalle para el paciente: oculta los diagnósticos diferenciales, que son solo para el médico. */
    @Transactional(readOnly = true)
    public EvaluacionDetalleDto evaluacion(Long usuarioId, Long evaluacionId) {
        Paciente p = delUsuario(usuarioId);
        Evaluacion e = evaluaciones.findById(evaluacionId)
                .filter(x -> x.getPaciente().getId().equals(p.getId()))
                .orElseThrow(() -> Errores.noEncontrado("Evaluación"));
        Map<String, Object> resultado = map.resultado(e);
        resultado.remove("posiblesCausas");
        resultado.remove("motor");
        return new EvaluacionDetalleDto(map.evaluacion(e), resultado,
                mensajes.findByEvaluacionIdOrderByIdAsc(e.getId()).stream().map(map::mensaje).toList(),
                revisionesDe(e.getId()), null);
    }

    List<RevisionDto> revisionesDe(Long evaluacionId) {
        return revisiones.findByEvaluacionIdOrderByCreadoEnDesc(evaluacionId).stream()
                .map(r -> new RevisionDto(r.getId(), r.getDecision(), r.getNota(),
                        medicos.findByUsuario_Id(r.getMedicoUsuarioId()).map(Medico::getNombre).orElse("Médico"),
                        r.getCreadoEn()))
                .toList();
    }

    private static String limpio(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
