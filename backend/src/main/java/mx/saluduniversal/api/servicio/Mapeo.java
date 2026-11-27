package mx.saluduniversal.api.servicio;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import mx.saluduniversal.api.config.AppProperties;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.dto.AdminDtos.MedicoDto;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Conversión de entidades a DTOs. Debe llamarse dentro de una transacción (relaciones LAZY). */
@Component
public class Mapeo {

    private final ObjectMapper json;
    private final ZoneId zona;

    public Mapeo(ObjectMapper json, AppProperties props) {
        this.json = json;
        this.zona = props.zona();
    }

    public Integer edad(LocalDate nacimiento) {
        return nacimiento == null ? null : Period.between(nacimiento, LocalDate.now(zona)).getYears();
    }

    public ExpedienteDto expediente(Paciente p) {
        String correo = p.getUsuario() != null ? p.getUsuario().getCorreo() : null;
        return new ExpedienteDto(p.getId(), p.getNombre(), correo, p.getFechaNacimiento(), edad(p.getFechaNacimiento()),
                p.getSexo(), p.getTelefono(), p.getTipoSangre(), p.getContactoEmergencia(),
                p.getAntecedentes(), p.getAlergias(), p.getMedicamentos());
    }

    public CitaDto cita(Cita c) {
        Paciente p = c.getPaciente();
        Medico m = c.getMedico();
        return new CitaDto(c.getId(), c.getFechaHora(), c.getDuracionMin(), c.getMotivo(), c.getEstado(), c.getNotas(),
                p.getId(), p.getNombre(), edad(p.getFechaNacimiento()),
                m.getId(), m.getNombre(), m.getEspecialidad(), m.getConsultorio(), c.getEvaluacionId());
    }

    public MensajeDto mensaje(MensajeChat m) {
        return new MensajeDto(m.getId(), m.getAutor(), m.getContenido(), m.getCreadoEn());
    }

    public SeguimientoDto seguimiento(Seguimiento s) {
        return new SeguimientoDto(s.getId(), s.getNota(), s.getIndicaciones(), s.getEstadoPaciente(),
                s.getProximaRevision(), s.getMedico().getNombre(), s.getEvaluacionId(), s.getCreadoEn());
    }

    public EvaluacionResumenDto evaluacion(Evaluacion e) {
        Paciente p = e.getPaciente();
        Object resumen = resultado(e).get("resumen");
        return new EvaluacionResumenDto(e.getId(), e.getEstado(), e.getUrgencia(), e.getMotivo(),
                resumen == null ? null : resumen.toString(), e.isAlarmaActivada(), e.getCreadoEn(), e.getFinalizadoEn(),
                p.getId(), p.getNombre(), edad(p.getFechaNacimiento()),
                e.getMedico() != null ? e.getMedico().getNombre() : null);
    }

    public MedicoDto medico(Medico m) {
        Usuario u = m.getUsuario();
        return new MedicoDto(m.getId(), u.getId(), m.getNombre(), u.getCorreo(), m.getEspecialidad(),
                m.getCedulaProfesional(), m.getTelefono(), m.getConsultorio(), u.isActivo(), m.getCreadoEn(),
                u.getUltimoAcceso());
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> resultado(Evaluacion e) {
        if (e.getResultadoIa() == null || e.getResultadoIa().isBlank()) return Collections.emptyMap();
        try {
            return new LinkedHashMap<>(json.readValue(e.getResultadoIa(), Map.class));
        } catch (RuntimeException ex) {
            return Collections.emptyMap();
        }
    }

    public String aJson(Object valor) {
        return json.writeValueAsString(valor);
    }
}
