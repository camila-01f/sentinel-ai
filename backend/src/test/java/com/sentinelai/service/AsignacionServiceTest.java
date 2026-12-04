package com.sentinelai.service;

import com.sentinelai.dto.AsignacionDTO;
import com.sentinelai.dto.AsignacionRequest;
import com.sentinelai.exception.ConflictoException;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AsignacionServiceTest {

    @Mock AsignacionRepository asignaciones;
    @Mock IncidenteRepository incidentes;
    @Mock RecursoRepository recursos;
    @Mock EstadoRepository estados;
    @Mock UsuarioRepository usuarios;
    @Mock BitacoraRepository bitacora;
    @InjectMocks AsignacionService service;

    private final UsuarioAutenticado supervisorToken = new UsuarioAutenticado(1, "supervisor@sentinel.test", "Supervisor Demo", "SUPERVISOR");
    private final Usuario supervisor = new Usuario(1, "Supervisor Demo", "supervisor@sentinel.test", "hash", new Rol(1, "SUPERVISOR"), true);
    private final Estado reportado = new Estado(1, "Reportado", (short) 1);
    private final Estado asignado = new Estado(2, "Asignado", (short) 2);
    private final Estado resuelto = new Estado(4, "Resuelto", (short) 4);
    private Incidente incidente;
    private Recurso ambulancia;

    @BeforeEach
    void preparar() {
        incidente = new Incidente();
        incidente.setId(10);
        incidente.setEstado(reportado);
        ambulancia = new Recurso(3, "Ambulancia A-02", new TipoRecurso(1, "Ambulancia"), true);
    }

    @Test
    void asignaRecursoYPasaElIncidenteAAsignado() {
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(recursos.findConTipoById(3)).thenReturn(Optional.of(ambulancia));
        when(usuarios.findById(1)).thenReturn(Optional.of(supervisor));
        when(estados.findByNombreIgnoreCase("Asignado")).thenReturn(Optional.of(asignado));
        when(asignaciones.saveAndFlush(any(Asignacion.class))).thenAnswer(inv -> inv.getArgument(0));

        AsignacionDTO dto = service.asignar(new AsignacionRequest(10, 3, "Llevar camilla"), supervisorToken);

        assertThat(dto.recursoNombre()).isEqualTo("Ambulancia A-02");
        assertThat(dto.activa()).isTrue();
        assertThat(ambulancia.isDisponible()).isFalse();
        assertThat(incidente.getEstado().getNombre()).isEqualTo("Asignado");

        ArgumentCaptor<Bitacora> captor = ArgumentCaptor.forClass(Bitacora.class);
        verify(bitacora).save(captor.capture());
        assertThat(captor.getValue().getEstadoAnterior().getNombre()).isEqualTo("Reportado");
        assertThat(captor.getValue().getEstadoNuevo().getNombre()).isEqualTo("Asignado");
        assertThat(captor.getValue().getComentario()).contains("Ambulancia A-02").contains("Llevar camilla");
    }

    @Test
    void segundoRecursoNoCambiaElEstado() {
        incidente.setEstado(asignado);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(recursos.findConTipoById(3)).thenReturn(Optional.of(ambulancia));
        when(usuarios.findById(1)).thenReturn(Optional.of(supervisor));
        when(asignaciones.saveAndFlush(any(Asignacion.class))).thenAnswer(inv -> inv.getArgument(0));

        service.asignar(new AsignacionRequest(10, 3, null), supervisorToken);

        assertThat(incidente.getEstado().getNombre()).isEqualTo("Asignado");
        verify(estados, never()).findByNombreIgnoreCase(any());
    }

    @Test
    void recursoOcupadoEsConflicto() {
        ambulancia.setDisponible(false);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));
        when(recursos.findConTipoById(3)).thenReturn(Optional.of(ambulancia));

        assertThatThrownBy(() -> service.asignar(new AsignacionRequest(10, 3, null), supervisorToken))
                .isInstanceOf(ConflictoException.class)
                .hasMessageContaining("no está disponible");
        verify(asignaciones, never()).saveAndFlush(any());
    }

    @Test
    void incidenteResueltoNoAdmiteAsignaciones() {
        incidente.setEstado(resuelto);
        when(incidentes.findConDetalleById(10)).thenReturn(Optional.of(incidente));

        assertThatThrownBy(() -> service.asignar(new AsignacionRequest(10, 3, null), supervisorToken))
                .isInstanceOf(ConflictoException.class);
        verify(recursos, never()).findConTipoById(any());
    }
}
