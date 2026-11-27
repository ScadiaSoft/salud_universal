package mx.saluduniversal.api.servicio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import mx.saluduniversal.api.config.AppProperties;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import mx.saluduniversal.api.repositorio.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Operación del médico: citas, bandeja de evaluaciones de la IA y seguimiento de pacientes. */
@Service
public class MedicoService {

    private static final Comparator<Evaluacion> POR_PRIORIDAD = Comparator
            .comparing((Evaluacion e) -> e.getUrgencia() == null ? 0 : e.getUrgencia().ordinal()).reversed()
            .thenComparing(Evaluacion::getCreadoEn);

    private final MedicoRepository medicos;
    private final PacienteRepository pacientes;
    private final EvaluacionRepository evaluaciones;
    private final MensajeChatRepository mensajes;
    private final RevisionMedicaRepository revisiones;
    private final CitaRepository citas;
    private final SeguimientoRepository seguimientos;
    private final PacienteService pacienteService;
    private final AuditoriaService auditoria;
    private final Mapeo map;
    private final ZoneId zona;

    public MedicoService(MedicoRepository medicos, PacienteRepository pacientes, EvaluacionRepository evaluaciones,
                         MensajeChatRepository mensajes, RevisionMedicaRepository revisiones, CitaRepository citas,
                         SeguimientoRepository seguimientos, PacienteService pacienteService,
                         AuditoriaService auditoria, Mapeo map, AppProperties props) {
        this.medicos = medicos;
        this.pacientes = pacientes;
        this.evaluaciones = evaluaciones;
        this.mensajes = mensajes;
        this.revisiones = revisiones;
        this.citas = citas;
        this.seguimientos = seguimientos;
        this.pacienteService = pacienteService;
        this.auditoria = auditoria;
        this.map = map;
        this.zona = props.zona();
    }

    private Medico actual(Long usuarioId) {
        return medicos.findByUsuario_Id(usuarioId).orElseThrow(() -> Errores.noEncontrado("Perfil de médico"));
    }

    // ---------------- Dashboard ----------------

    @Transactional(readOnly = true)
    public MedicoDashboardDto dashboard(Long usuarioId) {
        Medico m = actual(usuarioId);
        List<Cita> hoy = citasDelDia(m, LocalDate.now(zona));
        Instant ahora = Instant.now();
        long pendientesHoy = hoy.stream()
                .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA || c.getEstado() == EstadoCita.EN_CURSO).count();
        List<CitaDto> proximas = hoy.stream()
                .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA || c.getEstado() == EstadoCita.EN_CURSO)
                .filter(c -> c.getFechaHora().plusSeconds(c.getDuracionMin() * 60L).isAfter(ahora))
                .limit(4).map(map::cita).toList();
        List<Evaluacion> pendientes = new ArrayList<>(evaluaciones.porEstado(EstadoEvaluacion.PENDIENTE_REVISION));
        pendientes.sort(POR_PRIORIDAD);
        long urgentes = pendientes.stream()
                .filter(e -> e.getUrgencia() == Urgencia.URGENTE || e.getUrgencia() == Urgencia.ALTA).count();
        return new MedicoDashboardDto(m.getNombre(), m.getEspecialidad(), hoy.size(), pendientesHoy,
                pendientes.size(), urgentes, idsPacientes(m).size(), proximas,
                pendientes.stream().limit(5).map(map::evaluacion).toList());
    }

    // ---------------- Citas ----------------

    private List<Cita> citasDelDia(Medico m, LocalDate fecha) {
        Instant desde = fecha.atStartOfDay(zona).toInstant();
        Instant hasta = fecha.plusDays(1).atStartOfDay(zona).toInstant();
        return citas.delMedicoEntre(m.getId(), desde, hasta);
    }

    @Transactional(readOnly = true)
    public List<CitaDto> citas(Long usuarioId, LocalDate fecha) {
        return citasDelDia(actual(usuarioId), fecha == null ? LocalDate.now(zona) : fecha)
                .stream().map(map::cita).toList();
    }

    @Transactional
    public CitaDto cambiarEstadoCita(Long usuarioId, Long citaId, CambioEstadoCita req) {
        Medico m = actual(usuarioId);
        Cita c = citas.findById(citaId).filter(x -> x.getMedico().getId().equals(m.getId()))
                .orElseThrow(() -> Errores.noEncontrado("Cita"));
        c.setEstado(req.estado());
        if (req.notas() != null && !req.notas().isBlank()) c.setNotas(req.notas().trim());
        auditoria.registrar(usuarioId, AuditoriaService.ACTUALIZAR_CITA, "CITA", c.getId(),
                "Estado " + req.estado() + " · " + c.getPaciente().getNombre());
        return map.cita(c);
    }

    @Transactional
    public CitaDto agendar(Long usuarioId, CitaRequest req) {
        Medico m = actual(usuarioId);
        verificarAcceso(m, req.pacienteId());
        if (req.fechaHora().isBefore(Instant.now())) throw Errores.invalido("La cita debe ser en una fecha futura.");
        if (citas.existsByMedico_IdAndFechaHoraAndEstadoNotIn(m.getId(), req.fechaHora(),
                List.of(EstadoCita.CANCELADA, EstadoCita.NO_ASISTIO))) {
            throw Errores.conflicto("Ya tienes una cita agendada en ese horario.");
        }
        Paciente p = pacientes.findById(req.pacienteId()).orElseThrow(() -> Errores.noEncontrado("Paciente"));
        Cita c = new Cita();
        c.setPaciente(p);
        c.setMedico(m);
        c.setFechaHora(req.fechaHora());
        c.setDuracionMin(req.duracionMin() == null ? 30 : req.duracionMin());
        c.setMotivo(req.motivo());
        c.setEvaluacionId(req.evaluacionId());
        citas.save(c);
        auditoria.registrar(usuarioId, AuditoriaService.AGENDAR_CITA, "CITA", c.getId(), p.getNombre());
        return map.cita(c);
    }

    // ---------------- Evaluaciones de la IA ----------------

    @Transactional(readOnly = true)
    public List<EvaluacionResumenDto> bandeja(Long usuarioId, String filtro) {
        Medico m = actual(usuarioId);
        List<Evaluacion> lista;
        if ("revisadas".equalsIgnoreCase(filtro)) {
            lista = evaluaciones.revisadasPor(m.getId());
        } else {
            lista = new ArrayList<>(evaluaciones.porEstado(EstadoEvaluacion.PENDIENTE_REVISION));
            lista.sort(POR_PRIORIDAD);
        }
        return lista.stream().map(map::evaluacion).toList();
    }

    @Transactional
    public EvaluacionDetalleDto evaluacion(Long usuarioId, Long evaluacionId) {
        Medico m = actual(usuarioId);
        Evaluacion e = evaluaciones.findById(evaluacionId).orElseThrow(() -> Errores.noEncontrado("Evaluación"));
        if (e.getEstado() == EstadoEvaluacion.EN_CHAT) throw Errores.noEncontrado("Evaluación");
        if (e.getEstado() != EstadoEvaluacion.PENDIENTE_REVISION) verificarAcceso(m, e.getPaciente().getId());
        auditoria.registrar(usuarioId, AuditoriaService.VER_EVALUACION, "EVALUACION", e.getId(),
                e.getPaciente().getNombre());
        return new EvaluacionDetalleDto(map.evaluacion(e), map.resultado(e),
                mensajes.findByEvaluacionIdOrderByIdAsc(e.getId()).stream().map(map::mensaje).toList(),
                pacienteService.revisionesDe(e.getId()), map.expediente(e.getPaciente()));
    }

    @Transactional
    public EvaluacionResumenDto revisar(Long usuarioId, Long evaluacionId, RevisionRequest req) {
        Medico m = actual(usuarioId);
        Evaluacion e = evaluaciones.findById(evaluacionId).orElseThrow(() -> Errores.noEncontrado("Evaluación"));
        if (e.getEstado() == EstadoEvaluacion.EN_CHAT) throw Errores.invalido("El paciente aún no envía esta evaluación.");
        if (e.getMedico() != null && !e.getMedico().getId().equals(m.getId())) {
            throw Errores.conflicto("Esta evaluación ya fue revisada por " + e.getMedico().getNombre() + ".");
        }
        RevisionMedica r = new RevisionMedica();
        r.setEvaluacionId(e.getId());
        r.setMedicoUsuarioId(usuarioId);
        r.setDecision(req.decision());
        r.setNota(req.nota().trim());
        revisiones.save(r);

        if (req.decision() == DecisionRevision.MODIFICA && req.urgencia() != null) e.setUrgencia(req.urgencia());
        e.setMedico(m);
        e.setEstado(req.decision() == DecisionRevision.DESCARTA ? EstadoEvaluacion.CERRADA : EstadoEvaluacion.REVISADA);
        auditoria.registrar(usuarioId, AuditoriaService.REVISAR_EVALUACION, "EVALUACION", e.getId(),
                req.decision() + " · " + e.getPaciente().getNombre());
        return map.evaluacion(e);
    }

    // ---------------- Pacientes y seguimiento ----------------

    private Set<Long> idsPacientes(Medico m) {
        Set<Long> ids = new HashSet<>(citas.pacientesDelMedico(m.getId()));
        ids.addAll(evaluaciones.pacientesDelMedico(m.getId()));
        ids.addAll(seguimientos.pacientesDelMedico(m.getId()));
        return ids;
    }

    /** Un médico solo accede a pacientes con los que tiene relación o con una evaluación esperando revisión. */
    private void verificarAcceso(Medico m, Long pacienteId) {
        boolean acceso = citas.existsByPaciente_IdAndMedico_Id(pacienteId, m.getId())
                || evaluaciones.existsByPaciente_IdAndMedico_Id(pacienteId, m.getId())
                || seguimientos.existsByPaciente_IdAndMedico_Id(pacienteId, m.getId())
                || evaluaciones.existsByPaciente_IdAndEstado(pacienteId, EstadoEvaluacion.PENDIENTE_REVISION);
        if (!acceso) throw Errores.prohibido("No tienes relación clínica con este paciente.");
    }

    @Transactional(readOnly = true)
    public List<PacienteResumenDto> pacientes(Long usuarioId) {
        Medico m = actual(usuarioId);
        Set<Long> ids = idsPacientes(m);
        if (ids.isEmpty()) return List.of();
        Instant ahora = Instant.now();
        return pacientes.findByIdInOrderByNombreAsc(ids).stream().map(p -> {
            List<Evaluacion> evals = evaluaciones.delPaciente(p.getId()).stream()
                    .filter(e -> e.getEstado() != EstadoEvaluacion.EN_CHAT).toList();
            Optional<Seguimiento> seg = seguimientos.delPaciente(p.getId()).stream().findFirst();
            Instant proxima = citas.delPaciente(p.getId()).stream()
                    .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA && c.getFechaHora().isAfter(ahora))
                    .map(Cita::getFechaHora).min(Comparator.naturalOrder()).orElse(null);
            return new PacienteResumenDto(p.getId(), p.getNombre(), map.edad(p.getFechaNacimiento()), p.getSexo(),
                    evals.isEmpty() ? null : evals.getFirst().getUrgencia(),
                    evals.isEmpty() ? null : evals.getFirst().getCreadoEn(),
                    seg.map(Seguimiento::getCreadoEn).orElse(null),
                    seg.map(Seguimiento::getEstadoPaciente).orElse(null), proxima);
        }).toList();
    }

    @Transactional
    public PacienteDetalleDto paciente(Long usuarioId, Long pacienteId) {
        Medico m = actual(usuarioId);
        verificarAcceso(m, pacienteId);
        Paciente p = pacientes.findById(pacienteId).orElseThrow(() -> Errores.noEncontrado("Paciente"));
        auditoria.registrar(usuarioId, AuditoriaService.VER_EXPEDIENTE, "PACIENTE", p.getId(), p.getNombre());
        return new PacienteDetalleDto(map.expediente(p),
                evaluaciones.delPaciente(p.getId()).stream()
                        .filter(e -> e.getEstado() != EstadoEvaluacion.EN_CHAT).map(map::evaluacion).toList(),
                seguimientos.delPaciente(p.getId()).stream().map(map::seguimiento).toList(),
                citas.delPaciente(p.getId()).stream().map(map::cita).collect(Collectors.toList()));
    }

    @Transactional
    public SeguimientoDto registrarSeguimiento(Long usuarioId, Long pacienteId, SeguimientoRequest req) {
        Medico m = actual(usuarioId);
        verificarAcceso(m, pacienteId);
        Paciente p = pacientes.findById(pacienteId).orElseThrow(() -> Errores.noEncontrado("Paciente"));
        if (req.proximaRevision() != null && req.proximaRevision().isBefore(LocalDate.now(zona))) {
            throw Errores.invalido("La próxima revisión no puede ser en el pasado.");
        }
        Seguimiento s = new Seguimiento();
        s.setPaciente(p);
        s.setMedico(m);
        s.setEvaluacionId(req.evaluacionId());
        s.setNota(req.nota().trim());
        s.setIndicaciones(req.indicaciones() == null || req.indicaciones().isBlank() ? null : req.indicaciones().trim());
        s.setEstadoPaciente(req.estadoPaciente());
        s.setProximaRevision(req.proximaRevision());
        seguimientos.save(s);
        auditoria.registrar(usuarioId, AuditoriaService.REGISTRAR_SEGUIMIENTO, "PACIENTE", p.getId(), p.getNombre());
        return map.seguimiento(s);
    }
}
