package com.sentinelai.controller;

import com.sentinelai.dto.SugerenciaIaRequest;
import com.sentinelai.dto.ValidacionIaRequest;
import com.sentinelai.service.SugerenciaIaService;
import com.sentinelai.security.UsuarioAutenticado;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/ia/sugerencias")
public class SugerenciaIaController {

    private final SugerenciaIaService servicio;
    private final JdbcTemplate jdbc;

    public SugerenciaIaController(
        SugerenciaIaService servicio,
        JdbcTemplate jdbc
    ) {
        this.servicio = servicio;
        this.jdbc = jdbc;
    }

    private void comprobarAcceso(
        Long incidenteId, UsuarioAutenticado usuario
    ) {
        if (usuario == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Sesion requerida"
            );
        }

        List<Map<String, Object>> filas = jdbc.queryForList("""
            SELECT i.reportado_por, r.nombre AS rol
            FROM incidentes i
            JOIN usuarios u ON u.id = ? AND u.activo = TRUE
            JOIN roles r ON r.id = u.rol_id
            WHERE i.id = ?
            """, usuario.id(), incidenteId);

        if (filas.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Incidente no disponible"
            );
        }

        var fila = filas.get(0);
        String rol = (String) fila.get("rol");

        long propietario = ((Number)
            fila.get("reportado_por")).longValue();

        if ("SUPERVISOR".equals(rol)) return;

        if ("AGENTE".equals(rol) &&
            propietario == usuario.id().longValue()) return;

        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN, "Incidente no autorizado"
        );
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> guardar(
        @Valid @RequestBody SugerenciaIaRequest request,
        @AuthenticationPrincipal UsuarioAutenticado usuario
    ) {
        comprobarAcceso(request.incidenteId(), usuario);

        // La sugerencia se genera en el servidor.
        return servicio.obtenerPorIncidente(request.incidenteId());
    }

    @PostMapping("/incidente/{incidenteId}")
    @Transactional
    public Map<String, Object> obtenerPorIncidente(
        @PathVariable Long incidenteId,
        @AuthenticationPrincipal UsuarioAutenticado usuario
    ) {
        comprobarAcceso(incidenteId, usuario);
        return servicio.obtenerPorIncidente(incidenteId);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> consultar(
        @PathVariable Long id,
        @AuthenticationPrincipal UsuarioAutenticado usuario
    ) {
        var sugerencia = servicio.consultar(id);

        Long incidenteId = ((Number)
            sugerencia.get("incidente_id")).longValue();

        comprobarAcceso(incidenteId, usuario);
        return sugerencia;
    }

    @PostMapping("/{id}/validar")
    public Map<String, Object> validar(
        @PathVariable Long id,
        @Valid @RequestBody ValidacionIaRequest request,
        @AuthenticationPrincipal UsuarioAutenticado usuario
    ) {
        if (usuario == null) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED, "Sesion requerida"
            );
        }

        return servicio.validar(
            id, request, usuario.id().longValue()
        );
    }
}