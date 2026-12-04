package com.sentinelai.controller;

import com.sentinelai.config.SecurityConfig;
import com.sentinelai.dto.AsignacionDTO;
import com.sentinelai.security.JwtService;
import com.sentinelai.security.UsuarioAutenticado;
import com.sentinelai.service.AsignacionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Reglas de acceso de las asignaciones con el filtro JWT real. */
@WebMvcTest(AsignacionController.class)
@Import(SecurityConfig.class)
class OperacionSecurityTest {

    private static final String CUERPO = "{\"incidenteId\": 1, \"recursoId\": 2, \"observaciones\": \"Urgente\"}";

    @Autowired MockMvc mvc;
    @MockitoBean AsignacionService service;
    @MockitoBean JwtService jwtService;

    @BeforeEach
    void tokens() {
        when(jwtService.validar("token-supervisor")).thenReturn(Optional.of(
                new UsuarioAutenticado(1, "supervisor@sentinel.test", "Supervisor Demo", "SUPERVISOR")));
        when(jwtService.validar("token-agente")).thenReturn(Optional.of(
                new UsuarioAutenticado(2, "agente@sentinel.test", "Agente Demo", "AGENTE")));
    }

    @Test
    void agenteNoPuedeAsignarRecursos() throws Exception {
        mvc.perform(post("/api/asignaciones").header("Authorization", "Bearer token-agente")
                    .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
           .andExpect(status().isForbidden());
        verify(service, never()).asignar(any(), any());
    }

    @Test
    void supervisorAsignaRecursos() throws Exception {
        when(service.asignar(any(), any())).thenReturn(new AsignacionDTO(5, 1, 2, "Ambulancia A-02", "Ambulancia",
                "Supervisor Demo", LocalDateTime.now(), null, true));

        mvc.perform(post("/api/asignaciones").header("Authorization", "Bearer token-supervisor")
                    .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.recursoNombre").value("Ambulancia A-02"))
           .andExpect(jsonPath("$.activa").value(true));
    }

    @Test
    void asignacionSinRecursoResponde400() throws Exception {
        mvc.perform(post("/api/asignaciones").header("Authorization", "Bearer token-supervisor")
                    .contentType(MediaType.APPLICATION_JSON).content("{\"incidenteId\": 1}"))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.campos.recursoId").exists());
    }
}
