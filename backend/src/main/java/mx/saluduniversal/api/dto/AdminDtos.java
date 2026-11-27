package mx.saluduniversal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AdminDtos {

    private AdminDtos() {}

    public record MedicoDto(
            Long id, Long usuarioId, String nombre, String correo, String especialidad,
            String cedulaProfesional, String telefono, String consultorio,
            boolean activo, Instant creadoEn, Instant ultimoAcceso) {}

    public record AltaMedicoRequest(
            @NotBlank @Size(max = 120) String nombre,
            @NotBlank @Email @Size(max = 150) String correo,
            @NotBlank @Size(min = 8, max = 72) String passwordTemporal,
            @NotBlank @Size(max = 80) String especialidad,
            @NotBlank @Pattern(regexp = "\\d{7,8}", message = "La cédula profesional debe tener 7 u 8 dígitos")
            String cedulaProfesional,
            @Size(max = 20) String telefono,
            @Size(max = 60) String consultorio) {}

    public record CambioActivoRequest(@NotNull Boolean activo) {}

    public record BitacoraDto(
            Long id, Instant fecha, Long usuarioId, String nombre, String accion,
            String entidad, Long entidadId, String detalle) {}

    public record AdminResumenDto(long totalMedicos, long medicosActivos, long accionesHoy,
                                  long evaluacionesPendientes) {}
}
