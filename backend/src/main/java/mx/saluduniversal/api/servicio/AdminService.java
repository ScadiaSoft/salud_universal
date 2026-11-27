package mx.saluduniversal.api.servicio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import mx.saluduniversal.api.config.AppProperties;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.dto.AdminDtos.*;
import mx.saluduniversal.api.repositorio.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Funciones del jefe de departamento: alta y control de médicos, bitácora de actividad. */
@Service
public class AdminService {

    private static final int MAX_BITACORA = 500;

    private final UsuarioRepository usuarios;
    private final MedicoRepository medicos;
    private final AuditoriaRepository bitacora;
    private final EvaluacionRepository evaluaciones;
    private final PasswordEncoder encoder;
    private final AuditoriaService auditoria;
    private final Mapeo map;
    private final ZoneId zona;

    public AdminService(UsuarioRepository usuarios, MedicoRepository medicos, AuditoriaRepository bitacora,
                        EvaluacionRepository evaluaciones, PasswordEncoder encoder, AuditoriaService auditoria,
                        Mapeo map, AppProperties props) {
        this.usuarios = usuarios;
        this.medicos = medicos;
        this.bitacora = bitacora;
        this.evaluaciones = evaluaciones;
        this.encoder = encoder;
        this.auditoria = auditoria;
        this.map = map;
        this.zona = props.zona();
    }

    @Transactional(readOnly = true)
    public AdminResumenDto resumen() {
        List<Medico> todos = medicos.listarConUsuario();
        long activos = todos.stream().filter(m -> m.getUsuario().isActivo()).count();
        Instant inicioHoy = LocalDate.now(zona).atStartOfDay(zona).toInstant();
        return new AdminResumenDto(todos.size(), activos, bitacora.countByCreadoEnGreaterThanEqual(inicioHoy),
                evaluaciones.countByEstado(EstadoEvaluacion.PENDIENTE_REVISION));
    }

    @Transactional(readOnly = true)
    public List<MedicoDto> medicos() {
        return medicos.listarConUsuario().stream().map(map::medico).toList();
    }

    @Transactional
    public MedicoDto alta(Long adminId, AltaMedicoRequest req) {
        String correo = req.correo().trim().toLowerCase();
        if (usuarios.existsByCorreoIgnoreCase(correo)) throw Errores.conflicto("Ya existe una cuenta con ese correo.");
        if (medicos.existsByCedulaProfesionalIgnoreCase(req.cedulaProfesional().trim())) {
            throw Errores.conflicto("Ya hay un médico registrado con esa cédula profesional.");
        }
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setPasswordHash(encoder.encode(req.passwordTemporal()));
        u.setRol(Rol.MEDICO);
        u.setNombre(req.nombre().trim());
        usuarios.save(u);

        Medico m = new Medico();
        m.setUsuario(u);
        m.setNombre(u.getNombre());
        m.setEspecialidad(req.especialidad().trim());
        m.setCedulaProfesional(req.cedulaProfesional().trim());
        m.setTelefono(req.telefono());
        m.setConsultorio(req.consultorio());
        medicos.save(m);

        auditoria.registrar(adminId, AuditoriaService.ALTA_MEDICO, "MEDICO", m.getId(),
                m.getNombre() + " · " + m.getEspecialidad());
        return map.medico(m);
    }

    @Transactional
    public MedicoDto cambiarActivo(Long adminId, Long medicoId, boolean activo) {
        Medico m = medicos.findById(medicoId).orElseThrow(() -> Errores.noEncontrado("Médico"));
        m.getUsuario().setActivo(activo);
        auditoria.registrar(adminId, AuditoriaService.CAMBIAR_ESTADO_MEDICO, "MEDICO", m.getId(),
                (activo ? "Activado: " : "Desactivado: ") + m.getNombre());
        return map.medico(m);
    }

    /** Actividad de los médicos entre dos fechas (inclusive), opcionalmente de un solo médico. */
    @Transactional(readOnly = true)
    public List<BitacoraDto> bitacora(Long medicoId, LocalDate desde, LocalDate hasta, String accion) {
        LocalDate fin = hasta == null ? LocalDate.now(zona) : hasta;
        LocalDate inicio = desde == null ? fin.minusDays(7) : desde;
        if (inicio.isAfter(fin)) throw Errores.invalido("La fecha inicial no puede ser posterior a la final.");
        Instant i = inicio.atStartOfDay(zona).toInstant();
        Instant f = fin.plusDays(1).atStartOfDay(zona).toInstant();
        PageRequest pagina = PageRequest.of(0, MAX_BITACORA);

        List<Medico> lista = medicos.listarConUsuario();
        Map<Long, String> nombres = lista.stream()
                .collect(Collectors.toMap(m -> m.getUsuario().getId(), Medico::getNombre, (a, b) -> a));

        List<Auditoria> registros;
        if (medicoId != null) {
            Medico m = lista.stream().filter(x -> x.getId().equals(medicoId)).findFirst()
                    .orElseThrow(() -> Errores.noEncontrado("Médico"));
            registros = bitacora.porUsuario(m.getUsuario().getId(), i, f, pagina);
        } else {
            registros = bitacora.porRol(Rol.MEDICO, i, f, pagina);
        }
        return registros.stream()
                .filter(a -> accion == null || accion.isBlank() || accion.equalsIgnoreCase(a.getAccion()))
                .map(a -> new BitacoraDto(a.getId(), a.getCreadoEn(), a.getUsuarioId(),
                        nombres.getOrDefault(a.getUsuarioId(), "—"), a.getAccion(), a.getEntidad(),
                        a.getEntidadId(), a.getDetalle()))
                .toList();
    }
}
