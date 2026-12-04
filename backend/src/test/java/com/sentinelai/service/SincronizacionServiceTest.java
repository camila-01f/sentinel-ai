package com.sentinelai.service;

import com.sentinelai.dto.IncidenteDTO;
import com.sentinelai.dto.IncidenteRequest;
import com.sentinelai.dto.SyncResponse;
import com.sentinelai.exception.SolicitudInvalidaException;
import com.sentinelai.security.UsuarioAutenticado;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SincronizacionServiceTest {

    @Mock IncidenteService incidenteService;
    @Mock SugerenciaIaService sugerenciasIa;

    private ValidatorFactory factory;
    private SincronizacionService service;
    private final UsuarioAutenticado agente = new UsuarioAutenticado(2, "agente@sentinel.test", "Agente Demo", "AGENTE");

    @BeforeEach
    void preparar() {
        factory = Validation.buildDefaultValidatorFactory();
        Validator validator = factory.getValidator();
        service = new SincronizacionService(incidenteService, validator, sugerenciasIa);
    }

    @AfterEach
    void cerrar() {
        factory.close();
    }

    private IncidenteRequest valido(UUID uuid) {
        return new IncidenteRequest(uuid, "Poste caído bloqueando el paso vehicular", "TEXTO",
                13.69, -89.21, "Calle principal", 4, null, null);
    }

    private ResultadoRegistro resultado(int id, boolean creado) {
        IncidenteDTO dto = new IncidenteDTO(id, null, "x", "TEXTO", 0.0, 0.0, null, null, null, null, null,
                1, "Reportado", 2, "Agente Demo", null, null);
        return new ResultadoRegistro(dto, creado);
    }

    @Test
    void cuentaNuevosYDuplicados() {
        UUID nuevo = UUID.randomUUID(), repetido = UUID.randomUUID();
        when(incidenteService.registrar(argThat(r -> r != null && nuevo.equals(r.uuid())), eq(agente))).thenReturn(resultado(20, true));
        when(incidenteService.registrar(argThat(r -> r != null && repetido.equals(r.uuid())), eq(agente))).thenReturn(resultado(7, false));

        SyncResponse r = service.sincronizar(List.of(valido(nuevo), valido(repetido)), agente);

        assertThat(r.procesados()).isEqualTo(1);
        assertThat(r.duplicadosOmitidos()).isEqualTo(1);
        assertThat(r.rechazados()).isZero();
        assertThat(r.detalle()).extracting("resultado").containsExactly("CREADO", "DUPLICADO");
        verify(sugerenciasIa).obtenerPorIncidente(20L);
        verify(sugerenciasIa).obtenerPorIncidente(7L);
    }

    @Test
    void unIncidenteInvalidoNoDetieneALosDemas() {
        UUID bueno = UUID.randomUUID();
        IncidenteRequest malo = new IncidenteRequest(UUID.randomUUID(), "corto", "FAX", 200.0, 0.0, null, null, null, null);
        when(incidenteService.registrar(argThat(r -> r != null && bueno.equals(r.uuid())), eq(agente))).thenReturn(resultado(21, true));

        SyncResponse r = service.sincronizar(List.of(malo, valido(bueno)), agente);

        assertThat(r.procesados()).isEqualTo(1);
        assertThat(r.rechazados()).isEqualTo(1);
        assertThat(r.detalle().get(0).resultado()).isEqualTo("RECHAZADO");
        assertThat(r.detalle().get(0).mensaje()).isNotBlank();
        verify(incidenteService, times(1)).registrar(any(), any());
    }

    @Test
    void categoriaInexistenteSeRechaza() {
        UUID uuid = UUID.randomUUID();
        when(incidenteService.registrar(any(), any())).thenThrow(new SolicitudInvalidaException("No existe la categoría con id 99"));

        SyncResponse r = service.sincronizar(List.of(valido(uuid)), agente);

        assertThat(r.rechazados()).isEqualTo(1);
        assertThat(r.detalle().get(0).mensaje()).contains("categoría");
    }

    @Test
    void generaSugerenciaAlSincronizar() {
        when(incidenteService.registrar(any(), any()))
                .thenReturn(resultado(30, true));

        SyncResponse r = service.sincronizar(
                List.of(valido(UUID.randomUUID())), agente);

        assertThat(r.procesados()).isEqualTo(1);
        verify(sugerenciasIa).obtenerPorIncidente(30L);
    }

    @Test
    void permiteReintentarSiFallaLaSugerencia() {
        when(incidenteService.registrar(any(), any()))
                .thenReturn(resultado(31, true));

        when(sugerenciasIa.obtenerPorIncidente(31L))
                .thenThrow(new IllegalStateException("Fallo temporal"));

        SyncResponse r = service.sincronizar(
                List.of(valido(UUID.randomUUID())), agente);

        assertThat(r.rechazados()).isEqualTo(1);
        assertThat(r.procesados()).isZero();
    }
}
