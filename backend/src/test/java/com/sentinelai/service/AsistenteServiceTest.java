package com.sentinelai.service;

import com.sentinelai.security.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AsistenteServiceTest {

    private JdbcTemplate jdbc;
    private AsistenteService servicio;

    private final UsuarioAutenticado supervisor =
        new UsuarioAutenticado(1, "supervisor@test.local",
            "Supervisor", "SUPERVISOR");

    private final UsuarioAutenticado agente =
        new UsuarioAutenticado(2, "agente@test.local",
            "Agente", "AGENTE");

    @BeforeEach
    void preparar() {
        jdbc = mock(JdbcTemplate.class);
        servicio = new AsistenteService(jdbc);
    }

    @ParameterizedTest
    @CsvSource({
        "Cuantos incidentes criticos hay abiertos, CRITICOS_ABIERTOS",
        "Cuantos recursos estan disponibles, RECURSOS_DISPONIBLES",
        "Cuantos incidentes estan resueltos, RESUELTOS",
        "Cuantos incidentes estan pendientes de atencion, PENDIENTES_ATENCION",
        "Cuantos incidentes hay abiertos, ABIERTOS",
        "Cuantos incidentes hay, TOTAL_INCIDENTES",
        "\u00BFCu\u00E1ntos incidentes cr\u00EDticos hay abiertos?, CRITICOS_ABIERTOS"
    })
    void respondeConteos(String pregunta, String intencion) {
        when(jdbc.queryForObject(anyString(), eq(Long.class)))
            .thenReturn(7L);

        var resultado = servicio.consultar(pregunta, supervisor);

        assertTrue(resultado.soportada());
        assertEquals(intencion, resultado.intencion());
        assertEquals("POSTGRESQL", resultado.fuente());
        assertTrue(resultado.respuesta().contains("7"));
        assertEquals(7L, resultado.datos().get(0).get("total"));

        verify(jdbc).queryForObject(anyString(), eq(Long.class));
    }

    @ParameterizedTest
    @CsvSource({
        "Cuantos incidentes hay por categoria, POR_CATEGORIA",
        "Cuantos incidentes hay por prioridad, POR_PRIORIDAD"
    })
    void respondeAgrupaciones(String pregunta, String intencion) {
        when(jdbc.queryForList(anyString()))
            .thenReturn(List.of(Map.of(
                "nombre", "Ejemplo", "total", 3L)));

        var resultado = servicio.consultar(pregunta, supervisor);

        assertTrue(resultado.soportada());
        assertEquals(intencion, resultado.intencion());
        assertEquals(1, resultado.datos().size());
        assertTrue(resultado.respuesta().contains("Ejemplo: 3"));
    }

    @ParameterizedTest
    @CsvSource({
        "Cual es el clima",
        "Cuantos incidentes hubo ayer",
        "DROP TABLE incidentes",
        "Cuantos incidentes hay hoy",
        "Cuantos incidentes criticos de incendio hay abiertos",
        "Cuantos recursos no disponibles hay",
        "Cuantos incidentes abiertos hay por categoria",
        "No quiero incidentes resueltos",
        "Cuantas ambulancias hay entre los recursos disponibles",
        "Cuantos incidentes resueltos hay por prioridad"
    })
    void rechazaConsultasNoSoportadas(String pregunta) {
        var resultado = servicio.consultar(pregunta, supervisor);

        assertFalse(resultado.soportada());
        assertEquals("NO_SOPORTADA", resultado.intencion());
        assertTrue(resultado.datos().isEmpty());

        verifyNoInteractions(jdbc);
    }

    @Test
    void impideAccesoAlAgente() {
        var error = assertThrows(ResponseStatusException.class,
            () -> servicio.consultar("Cuantos incidentes hay", agente));

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(jdbc);
    }

    @Test
    void impideAccesoSinUsuario() {
        var error = assertThrows(ResponseStatusException.class,
            () -> servicio.consultar("Cuantos incidentes hay", null));

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(jdbc);
    }
}