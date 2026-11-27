package mx.saluduniversal.api.servicio;

import java.time.Instant;
import mx.saluduniversal.api.dominio.Paciente;
import mx.saluduniversal.api.dominio.Rol;
import mx.saluduniversal.api.dominio.Usuario;
import mx.saluduniversal.api.dto.AuthDtos.*;
import mx.saluduniversal.api.repositorio.PacienteRepository;
import mx.saluduniversal.api.repositorio.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final AuditoriaService auditoria;

    public AuthService(UsuarioRepository usuarios, PacienteRepository pacientes, PasswordEncoder encoder,
                       TokenService tokens, AuditoriaService auditoria) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.encoder = encoder;
        this.tokens = tokens;
        this.auditoria = auditoria;
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        Usuario u = usuarios.findByCorreoIgnoreCase(req.correo().trim())
                .filter(x -> encoder.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo o contraseña incorrectos"));
        if (!u.isActivo()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tu cuenta está desactivada. Contacta al jefe de departamento.");
        }
        u.setUltimoAcceso(Instant.now());
        auditoria.registrar(u.getId(), AuditoriaService.INICIO_SESION, "USUARIO", u.getId(), null);
        return respuesta(u);
    }

    @Transactional
    public AuthResponse registrarPaciente(RegistroPacienteRequest req) {
        String correo = req.correo().trim().toLowerCase();
        if (usuarios.existsByCorreoIgnoreCase(correo)) {
            throw Errores.conflicto("Ya existe una cuenta con ese correo");
        }
        Usuario u = new Usuario();
        u.setCorreo(correo);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setRol(Rol.PACIENTE);
        u.setNombre(req.nombre().trim());
        u.setUltimoAcceso(Instant.now());
        usuarios.save(u);

        Paciente p = new Paciente();
        p.setUsuario(u);
        p.setNombre(u.getNombre());
        p.setFechaNacimiento(req.fechaNacimiento());
        p.setSexo(req.sexo());
        p.setEsFicticio(false);
        pacientes.save(p);

        auditoria.registrar(u.getId(), AuditoriaService.REGISTRO_PACIENTE, "PACIENTE", p.getId(), null);
        return respuesta(u);
    }

    @Transactional(readOnly = true)
    public UsuarioDto yo(Long usuarioId) {
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> Errores.noEncontrado("Usuario"));
        return dto(u);
    }

    private AuthResponse respuesta(Usuario u) {
        return new AuthResponse(tokens.generar(u), dto(u));
    }

    private UsuarioDto dto(Usuario u) {
        return new UsuarioDto(u.getId(), u.getCorreo(), u.getRol(), u.getNombre());
    }
}
