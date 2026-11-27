package mx.saluduniversal.api.web;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import mx.saluduniversal.api.dto.AdminDtos.*;
import mx.saluduniversal.api.servicio.AdminService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Jefe de departamento. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService admin;

    public AdminController(AdminService admin) {
        this.admin = admin;
    }

    @GetMapping("/resumen")
    public AdminResumenDto resumen() {
        return admin.resumen();
    }

    @GetMapping("/medicos")
    public List<MedicoDto> medicos() {
        return admin.medicos();
    }

    @PostMapping("/medicos")
    @ResponseStatus(HttpStatus.CREATED)
    public MedicoDto alta(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AltaMedicoRequest req) {
        return admin.alta(Sesion.usuarioId(jwt), req);
    }

    @PatchMapping("/medicos/{id}/activo")
    public MedicoDto cambiarActivo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody CambioActivoRequest req) {
        return admin.cambiarActivo(Sesion.usuarioId(jwt), id, req.activo());
    }

    @GetMapping("/bitacora")
    public List<BitacoraDto> bitacora(
            @RequestParam(required = false) Long medicoId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) String accion) {
        return admin.bitacora(medicoId, desde, hasta, accion);
    }
}
