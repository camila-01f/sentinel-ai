package com.sentinelai.controller;

import com.sentinelai.dto.AsignacionDTO;
import com.sentinelai.dto.AsignacionRequest;
import com.sentinelai.security.UsuarioAutenticado;
import com.sentinelai.service.AsignacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AsignacionController {

    private final AsignacionService service;

    public AsignacionController(AsignacionService service) {
        this.service = service;
    }

    /** POST /api/asignaciones -> asigna un recurso disponible (solo SUPERVISOR, ver SecurityConfig) */
    @PostMapping("/asignaciones")
    public ResponseEntity<AsignacionDTO> asignar(@Valid @RequestBody AsignacionRequest request,
                                                 @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.asignar(request, usuario));
    }

    /** GET /api/incidentes/{id}/asignaciones -> recursos asignados al incidente (activos e históricos) */
    @GetMapping("/incidentes/{id}/asignaciones")
    public List<AsignacionDTO> listar(@PathVariable Integer id) {
        return service.listarPorIncidente(id);
    }
}
