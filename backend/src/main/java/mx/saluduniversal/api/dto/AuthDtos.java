package mx.saluduniversal.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import mx.saluduniversal.api.dominio.Rol;

public final class AuthDtos {

    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank @Email String correo,
            @NotBlank String password) {}

    public record RegistroPacienteRequest(
            @NotBlank @Size(max = 120) String nombre,
            @NotBlank @Email @Size(max = 150) String correo,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull @Past LocalDate fechaNacimiento,
            @Size(max = 10) String sexo) {}

    public record UsuarioDto(Long id, String correo, Rol rol, String nombre) {}

    public record AuthResponse(String token, UsuarioDto usuario) {}
}
