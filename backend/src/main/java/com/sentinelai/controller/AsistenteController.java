package com.sentinelai.controller;

import com.sentinelai.dto.AsistenteRequest;
import com.sentinelai.dto.AsistenteResponse;
import com.sentinelai.security.UsuarioAutenticado;
import com.sentinelai.service.AsistenteService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ia/asistente")
public class AsistenteController {

    private final AsistenteService servicio;

    public AsistenteController(AsistenteService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    public AsistenteResponse consultar(
            @Valid @RequestBody AsistenteRequest request,
            @AuthenticationPrincipal UsuarioAutenticado usuario) {

        return servicio.consultar(request.pregunta(), usuario);
    }
}