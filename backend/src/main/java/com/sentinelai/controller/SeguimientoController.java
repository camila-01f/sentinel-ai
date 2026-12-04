package com.sentinelai.controller;

import com.sentinelai.dto.BitacoraDTO;
import com.sentinelai.dto.CambioEstadoRequest;
import com.sentinelai.dto.IncidenteDTO;
import com.sentinelai.dto.SyncRequest;
import com.sentinelai.dto.SyncResponse;
import com.sentinelai.security.UsuarioAutenticado;
import com.sentinelai.service.SeguimientoService;
import com.sentinelai.service.SincronizacionService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Estado, bitácora y sincronización offline de incidentes. */
@RestController
@RequestMapping("/api/incidentes")
public class SeguimientoController {

    private final SeguimientoService seguimiento;
    private final SincronizacionService sincronizacion;

    public SeguimientoController(SeguimientoService seguimiento, SincronizacionService sincronizacion) {
        this.seguimiento = seguimiento;
        this.sincronizacion = sincronizacion;
    }

    /** PATCH /api/incidentes/{id}/estado -> avanza al estado siguiente y lo registra en la bitácora */
    @PatchMapping("/{id}/estado")
    public IncidenteDTO cambiarEstado(@PathVariable Integer id, @Valid @RequestBody CambioEstadoRequest request,
                                      @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return seguimiento.cambiarEstado(id, request, usuario);
    }

    /** GET /api/incidentes/{id}/bitacora -> historial del incidente en orden cronológico */
    @GetMapping("/{id}/bitacora")
    public List<BitacoraDTO> bitacora(@PathVariable Integer id) {
        return seguimiento.bitacora(id);
    }

    /** POST /api/incidentes/sincronizar -> recibe los incidentes registrados sin conexión */
    @PostMapping("/sincronizar")
    public SyncResponse sincronizar(@Valid @RequestBody SyncRequest request,
                                    @AuthenticationPrincipal UsuarioAutenticado usuario) {
        return sincronizacion.sincronizar(request.incidentes(), usuario);
    }
}
