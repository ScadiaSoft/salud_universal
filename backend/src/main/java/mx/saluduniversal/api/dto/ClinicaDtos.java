package mx.saluduniversal.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import mx.saluduniversal.api.dominio.AutorMensaje;
import mx.saluduniversal.api.dominio.DecisionRevision;
import mx.saluduniversal.api.dominio.EstadoCita;
import mx.saluduniversal.api.dominio.EstadoEvaluacion;
import mx.saluduniversal.api.dominio.EstadoPaciente;
import mx.saluduniversal.api.dominio.Urgencia;

/** DTOs compartidos por las vistas de paciente y médico. */
public final class ClinicaDtos {

    private ClinicaDtos() {}

    // ---------- Expediente ----------

    public record ExpedienteDto(
            Long id, String nombre, String correo, LocalDate fechaNacimiento, Integer edad, String sexo,
            String telefono, String tipoSangre, String contactoEmergencia,
            String antecedentes, String alergias, String medicamentos) {}

    /** Campos que el propio paciente puede actualizar. */
    public record ExpedienteUpdate(
            @Size(max = 20) String telefono,
            @Size(max = 5) String tipoSangre,
            @Size(max = 160) String contactoEmergencia,
            @Size(max = 4000) String antecedentes,
            @Size(max = 2000) String alergias,
            @Size(max = 2000) String medicamentos) {}

    // ---------- Citas ----------

    public record CitaDto(
            Long id, Instant fechaHora, Integer duracionMin, String motivo, EstadoCita estado, String notas,
            Long pacienteId, String pacienteNombre, Integer pacienteEdad,
            Long medicoId, String medicoNombre, String especialidad, String consultorio,
            Long evaluacionId) {}

    public record CitaRequest(
            @NotNull Long pacienteId,
            @NotNull Instant fechaHora,
            @Min(10) @Max(240) Integer duracionMin,
            @Size(max = 250) String motivo,
            Long evaluacionId) {}

    public record CambioEstadoCita(@NotNull EstadoCita estado, @Size(max = 2000) String notas) {}

    // ---------- Evaluaciones / chat ----------

    public record MensajeDto(Long id, AutorMensaje autor, String contenido, Instant creadoEn) {}

    public record EvaluacionResumenDto(
            Long id, EstadoEvaluacion estado, Urgencia urgencia, String motivo, String resumen,
            boolean alarmaActivada, Instant creadoEn, Instant finalizadoEn,
            Long pacienteId, String pacienteNombre, Integer pacienteEdad, String medicoNombre) {}

    public record RevisionDto(Long id, DecisionRevision decision, String nota, String medicoNombre, Instant creadoEn) {}

    public record EvaluacionDetalleDto(
            EvaluacionResumenDto resumen,
            Map<String, Object> resultadoIa,
            List<MensajeDto> mensajes,
            List<RevisionDto> revisiones,
            ExpedienteDto paciente) {}

    public record ChatDto(Long evaluacionId, EstadoEvaluacion estado, boolean alarmaActivada,
                          boolean puedeFinalizar, List<MensajeDto> mensajes) {}

    public record MensajeRequest(@NotBlank @Size(max = 2000) String contenido) {}

    public record ChatRespuestaDto(MensajeDto mensajePaciente, MensajeDto respuesta,
                                   boolean alarma, boolean puedeFinalizar) {}

    public record RevisionRequest(
            @NotNull DecisionRevision decision,
            @NotBlank @Size(max = 4000) String nota,
            Urgencia urgencia) {}

    // ---------- Seguimiento ----------

    public record SeguimientoDto(
            Long id, String nota, String indicaciones, EstadoPaciente estadoPaciente, LocalDate proximaRevision,
            String medicoNombre, Long evaluacionId, Instant creadoEn) {}

    public record SeguimientoRequest(
            @NotBlank @Size(max = 4000) String nota,
            @Size(max = 4000) String indicaciones,
            EstadoPaciente estadoPaciente,
            LocalDate proximaRevision,
            Long evaluacionId) {}

    // ---------- Dashboards ----------

    public record PacienteDashboardDto(
            String nombre, CitaDto proximaCita, SeguimientoDto ultimoSeguimiento,
            List<EvaluacionResumenDto> evaluacionesRecientes,
            long totalEvaluaciones, long enRevision, boolean tieneChatActivo) {}

    public record MedicoDashboardDto(
            String nombre, String especialidad,
            long citasHoy, long citasPendientesHoy, long evaluacionesPendientes, long urgentesPendientes,
            long pacientesEnSeguimiento,
            List<CitaDto> proximasCitas, List<EvaluacionResumenDto> evaluacionesPrioritarias) {}

    public record PacienteResumenDto(
            Long id, String nombre, Integer edad, String sexo,
            Urgencia ultimaUrgencia, Instant ultimaEvaluacion, Instant ultimoSeguimiento,
            EstadoPaciente estadoPaciente, Instant proximaCita) {}

    public record PacienteDetalleDto(
            ExpedienteDto expediente,
            List<EvaluacionResumenDto> evaluaciones,
            List<SeguimientoDto> seguimientos,
            List<CitaDto> citas) {}
}
