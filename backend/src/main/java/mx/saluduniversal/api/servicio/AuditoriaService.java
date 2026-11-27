package mx.saluduniversal.api.servicio;

import mx.saluduniversal.api.dominio.Auditoria;
import mx.saluduniversal.api.repositorio.AuditoriaRepository;
import org.springframework.stereotype.Service;

/** Registra en la bitácora las acciones relevantes (accesos a expedientes, revisiones, altas, etc.). */
@Service
public class AuditoriaService {

    public static final String INICIO_SESION = "INICIO_SESION";
    public static final String VER_EXPEDIENTE = "VER_EXPEDIENTE";
    public static final String VER_EVALUACION = "VER_EVALUACION";
    public static final String REVISAR_EVALUACION = "REVISAR_EVALUACION";
    public static final String REGISTRAR_SEGUIMIENTO = "REGISTRAR_SEGUIMIENTO";
    public static final String AGENDAR_CITA = "AGENDAR_CITA";
    public static final String ACTUALIZAR_CITA = "ACTUALIZAR_CITA";
    public static final String ALTA_MEDICO = "ALTA_MEDICO";
    public static final String CAMBIAR_ESTADO_MEDICO = "CAMBIAR_ESTADO_MEDICO";
    public static final String ACTUALIZAR_EXPEDIENTE = "ACTUALIZAR_EXPEDIENTE";
    public static final String FINALIZAR_EVALUACION = "FINALIZAR_EVALUACION";
    public static final String REGISTRO_PACIENTE = "REGISTRO_PACIENTE";

    private final AuditoriaRepository repo;

    public AuditoriaService(AuditoriaRepository repo) {
        this.repo = repo;
    }

    public void registrar(Long usuarioId, String accion, String entidad, Long entidadId, String detalle) {
        Auditoria a = new Auditoria();
        a.setUsuarioId(usuarioId);
        a.setAccion(accion);
        a.setEntidad(entidad);
        a.setEntidadId(entidadId);
        a.setDetalle(detalle == null ? null : detalle.length() > 300 ? detalle.substring(0, 297) + "..." : detalle);
        repo.save(a);
    }
}
