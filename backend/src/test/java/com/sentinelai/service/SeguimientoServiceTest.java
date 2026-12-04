package com.sentinelai.service;

import com.sentinelai.dto.CambioEstadoRequest;
import com.sentinelai.dto.IncidenteDTO;
import com.sentinelai.exception.ConflictoException;
import com.sentinelai.exception.PermisoDenegadoException;
import com.sentinelai.model.*;
import com.sentinelai.repository.*;
import com.sentinelai.security.UsuarioAutenticado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SeguimientoServiceTest {

    @Mock IncidenteRepository incidentes;
    @Mock EstadoRepository estados;
    @Mock AsignacionRepository asignaciones;
    @Mock UsuarioRepository usuarios;
    @Mock BitacoraRepository bitacora;
    @InjectMocks SeguimientoService service;

    private final UsuarioAutenticado agenteToken = new UsuarioAutenticado(2, "agente@sentinel.test", "Agente Demo", "AGENTE");
    private final UsuarioAutenticado supervisorToken = new UsuarioAutenticado(1, "supervisor@sentinel.test", "Supervisor Demo", "SUPERVISOR");
    private final Usuario agente = new Usuario(2, "Agente Demo", "agente@sentinel.test", "hash", new Rol(2, "AGENTE"), true);
    private final Usuario supervisor = new Usuario(1, "Supervisor Demo", "supervisor@sentinel.test", "hash", new Rol(1, "SUPERVISOR"), true);

    private final Estado reportado = new Estado(1, "Reportado", (short) 1);
    private final Estado asignado = new Estado(2, "Asignado", (short) 2);
    private final Estado enAtencion = new Estado(3, "En atención", (short) 3);
    private final Estado resuelto = new Estado(4, "Resuelto", (short) 4);
    private final Estado cerrado = new Estado(5, "Cerrado", (short) 5);
    private Incidente incidente;

    @BeforeEach
    void preparar() {
        incidente = new Incidente();
        incidente.setId(10);
        incidente.setUuid(java.util.UUID.randomUUID());
        incidente.setDescripcion("Árbol caído sobre la calle principal");
        incidente.setOrigen("TEXTO");
        incidente.setReportadoPor(agente);
        incidente.setFechaReporte(LocalDateTime.now());
    }

    @Test
    void avanzaAlEstadoSiguienteYRegistraBitacora() {
        incidente.setEstado(asignado);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(3)).thenReturn(Optional.of(enAtencion));
        when(usuarios.findById(2)).thenReturn(Optional.of(agente));

        IncidenteDTO dto = service.cambiarEstado(10, new CambioEstadoRequest(3, "Cuadrilla en el lugar"), agenteToken);

        assertThat(dto.estadoNombre()).isEqualTo("En atención");
        ArgumentCaptor<Bitacora> captor = ArgumentCaptor.forClass(Bitacora.class);
        verify(bitacora).save(captor.capture());
        assertThat(captor.getValue().getEstadoAnterior().getNombre()).isEqualTo("Asignado");
        assertThat(captor.getValue().getComentario()).isEqualTo("Cuadrilla en el lugar");
    }

    @Test
    void noSePuedeSaltarEstados() {
        incidente.setEstado(reportado);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(4)).thenReturn(Optional.of(resuelto));

        assertThatThrownBy(() -> service.cambiarEstado(10, new CambioEstadoRequest(4, null), agenteToken))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("orden");
        verify(bitacora, never()).save(any());
    }

    @Test
    void asignadoRequiereUnRecursoAsignado() {
        incidente.setEstado(reportado);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(2)).thenReturn(Optional.of(asignado));
        when(asignaciones.existsByIncidenteIdAndFechaLiberacionIsNull(10)).thenReturn(false);

        assertThatThrownBy(() -> service.cambiarEstado(10, new CambioEstadoRequest(2, null), supervisorToken))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("asigna un recurso");
    }

    @Test
    void alResolverseLiberaLosRecursos() {
        incidente.setEstado(enAtencion);
        Recurso ambulancia = new Recurso(1, "Ambulancia A-01", new TipoRecurso(1, "Ambulancia"), false);
        Asignacion activa = new Asignacion(incidente, ambulancia, supervisor);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(4)).thenReturn(Optional.of(resuelto));
        when(usuarios.findById(2)).thenReturn(Optional.of(agente));
        when(asignaciones.findByIncidenteIdAndFechaLiberacionIsNull(10)).thenReturn(List.of(activa));

        service.cambiarEstado(10, new CambioEstadoRequest(4, "Atendido"), agenteToken);

        assertThat(ambulancia.isDisponible()).isTrue();
        assertThat(activa.isActiva()).isFalse();
        assertThat(incidente.getEstado().getNombre()).isEqualTo("Resuelto");
    }

    @Test
    void soloElSupervisorPuedeCerrar() {
        incidente.setEstado(resuelto);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(5)).thenReturn(Optional.of(cerrado));

        assertThatThrownBy(() -> service.cambiarEstado(10, new CambioEstadoRequest(5, null), agenteToken))
                .isInstanceOf(PermisoDenegadoException.class);
        verify(bitacora, never()).save(any());
    }

    @Test
    void incidenteCerradoNoSeModifica() {
        incidente.setEstado(cerrado);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(estados.findById(4)).thenReturn(Optional.of(resuelto));

        assertThatThrownBy(() -> service.cambiarEstado(10, new CambioEstadoRequest(4, null), supervisorToken))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("cerrado");
    }
}
