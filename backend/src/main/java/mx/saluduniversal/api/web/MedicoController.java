package mx.saluduniversal.api.web;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import mx.saluduniversal.api.servicio.MedicoService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/medico")
public class MedicoController {

    private final MedicoService medicos;

    public MedicoController(MedicoService medicos) {
        this.medicos = medicos;
    }

    @GetMapping("/dashboard")
    public MedicoDashboardDto dashboard(@AuthenticationPrincipal Jwt jwt) {
        return medicos.dashboard(Sesion.usuarioId(jwt));
    }

    @GetMapping("/citas")
    public List<CitaDto> citas(@AuthenticationPrincipal Jwt jwt,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return medicos.citas(Sesion.usuarioId(jwt), fecha);
    }

    @PostMapping("/citas")
    @ResponseStatus(HttpStatus.CREATED)
    public CitaDto agendar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CitaRequest req) {
        return medicos.agendar(Sesion.usuarioId(jwt), req);
    }

    @PatchMapping("/citas/{id}")
    public CitaDto cambiarEstado(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                 @Valid @RequestBody CambioEstadoCita req) {
        return medicos.cambiarEstadoCita(Sesion.usuarioId(jwt), id, req);
    }

    /** filtro = pendientes (por defecto) | revisadas */
    @GetMapping("/evaluaciones")
    public List<EvaluacionResumenDto> evaluaciones(@AuthenticationPrincipal Jwt jwt,
                                                   @RequestParam(defaultValue = "pendientes") String filtro) {
        return medicos.bandeja(Sesion.usuarioId(jwt), filtro);
    }

    @GetMapping("/evaluaciones/{id}")
    public EvaluacionDetalleDto evaluacion(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return medicos.evaluacion(Sesion.usuarioId(jwt), id);
    }

    @PostMapping("/evaluaciones/{id}/revision")
    public EvaluacionResumenDto revisar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @Valid @RequestBody RevisionRequest req) {
        return medicos.revisar(Sesion.usuarioId(jwt), id, req);
    }

    @GetMapping("/pacientes")
    public List<PacienteResumenDto> pacientes(@AuthenticationPrincipal Jwt jwt) {
        return medicos.pacientes(Sesion.usuarioId(jwt));
    }

    @GetMapping("/pacientes/{id}")
    public PacienteDetalleDto paciente(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return medicos.paciente(Sesion.usuarioId(jwt), id);
    }

    @PostMapping("/pacientes/{id}/seguimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public SeguimientoDto seguimiento(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @Valid @RequestBody SeguimientoRequest req) {
        return medicos.registrarSeguimiento(Sesion.usuarioId(jwt), id, req);
    }
}
