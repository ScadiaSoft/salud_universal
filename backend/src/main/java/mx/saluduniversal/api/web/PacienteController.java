package mx.saluduniversal.api.web;

import jakarta.validation.Valid;
import java.util.List;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import mx.saluduniversal.api.servicio.ChatService;
import mx.saluduniversal.api.servicio.PacienteService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/paciente")
public class PacienteController {

    private final PacienteService pacientes;
    private final ChatService chat;

    public PacienteController(PacienteService pacientes, ChatService chat) {
        this.pacientes = pacientes;
        this.chat = chat;
    }

    @GetMapping("/dashboard")
    public PacienteDashboardDto dashboard(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.dashboard(Sesion.usuarioId(jwt));
    }

    @GetMapping("/expediente")
    public ExpedienteDto expediente(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.expediente(Sesion.usuarioId(jwt));
    }

    @PutMapping("/expediente")
    public ExpedienteDto actualizarExpediente(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExpedienteUpdate req) {
        return pacientes.actualizarExpediente(Sesion.usuarioId(jwt), req);
    }

    @GetMapping("/citas")
    public List<CitaDto> citas(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.citas(Sesion.usuarioId(jwt));
    }

    @GetMapping("/seguimientos")
    public List<SeguimientoDto> seguimientos(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.seguimientos(Sesion.usuarioId(jwt));
    }

    @GetMapping("/evaluaciones")
    public List<EvaluacionResumenDto> evaluaciones(@AuthenticationPrincipal Jwt jwt) {
        return pacientes.evaluaciones(Sesion.usuarioId(jwt));
    }

    @GetMapping("/evaluaciones/{id}")
    public EvaluacionDetalleDto evaluacion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return pacientes.evaluacion(Sesion.usuarioId(jwt), id);
    }

    // ----- Asistente (chatbot) -----

    @GetMapping("/chat")
    public ResponseEntity<ChatDto> chatActivo(@AuthenticationPrincipal Jwt jwt) {
        return chat.activa(Sesion.usuarioId(jwt)).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/chat")
    public ChatDto iniciarChat(@AuthenticationPrincipal Jwt jwt) {
        return chat.iniciar(Sesion.usuarioId(jwt));
    }

    @PostMapping("/chat/{id}/mensajes")
    public ChatRespuestaDto enviar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody MensajeRequest req) {
        return chat.enviar(Sesion.usuarioId(jwt), id, req.contenido());
    }

    @PostMapping("/chat/{id}/finalizar")
    public EvaluacionResumenDto finalizar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return chat.finalizar(Sesion.usuarioId(jwt), id);
    }
}
