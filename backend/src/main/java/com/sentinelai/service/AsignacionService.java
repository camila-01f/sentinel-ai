package com.sentinelai.service;

import com.sentinelai.dto.AsignacionDTO;
import com.sentinelai.dto.AsignacionRequest;
import com.sentinelai.exception.ConflictoException;
import com.sentinelai.exception.RecursoNoEncontradoException;
import com.sentinelai.exception.SolicitudInvalidaException;
import com.sentinelai.model.*;
import com.sentinelai.repository.*;
import com.sentinelai.security.UsuarioAutenticado;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class AsignacionService {

    private final AsignacionRepository asignaciones;
    private final IncidenteRepository incidentes;
    private final RecursoRepository recursos;
    private final EstadoRepository estados;
    private final UsuarioRepository usuarios;
    private final BitacoraRepository bitacora;

    public AsignacionService(AsignacionRepository asignaciones, IncidenteRepository incidentes,
                             RecursoRepository recursos, EstadoRepository estados,
                             UsuarioRepository usuarios, BitacoraRepository bitacora) {
        this.asignaciones = asignaciones;
        this.incidentes = incidentes;
        this.recursos = recursos;
        this.estados = estados;
        this.usuarios = usuarios;
        this.bitacora = bitacora;
    }

    /**
     * Asigna un recurso disponible a un incidente abierto.
     * El recurso queda ocupado y, si el incidente estaba "Reportado", pasa a "Asignado".
     * Todo queda registrado en la bitácora.
     */
    public AsignacionDTO asignar(AsignacionRequest request, UsuarioAutenticado autenticado) {
        Incidente incidente = incidentes.findConDetalleById(request.incidenteId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el incidente con id " + request.incidenteId()));
        Estado actual = incidente.getEstado();
        if (EstadosIncidente.esFinal(actual.getNombre())) {
            throw new ConflictoException("El incidente está " + actual.getNombre().toLowerCase() + " y ya no admite asignaciones");
        }

        Recurso recurso = recursos.findConTipoById(request.recursoId())
                .orElseThrow(() -> new SolicitudInvalidaException("No existe el recurso con id " + request.recursoId()));
        if (!recurso.isDisponible()) {
            throw new ConflictoException("El recurso " + recurso.getNombre() + " no está disponible");
        }

        Usuario supervisor = usuarios.findById(autenticado.id())
                .orElseThrow(() -> new SolicitudInvalidaException("El usuario del token ya no existe"));

        recurso.setDisponible(false);
        // saveAndFlush: si otro usuario asignó el mismo recurso al mismo tiempo, el índice único
        // uq_asignacion_activa lo rechaza aquí y el manejador de errores responde 409.
        Asignacion asignacion = asignaciones.saveAndFlush(new Asignacion(incidente, recurso, supervisor));

        Estado nuevo = actual;
        if (EstadosIncidente.REPORTADO.equalsIgnoreCase(actual.getNombre())) {
            nuevo = estados.findByNombreIgnoreCase(EstadosIncidente.ASIGNADO)
                    .orElseThrow(() -> new IllegalStateException("Falta el estado Asignado en la base de datos"));
            incidente.setEstado(nuevo);
        }

        String detalle = "Se asigna " + recurso.getNombre();
        if (request.observaciones() != null && !request.observaciones().isBlank()) {
            detalle += ". " + request.observaciones().trim();
        }
        bitacora.save(new Bitacora(incidente, supervisor, actual, nuevo, detalle));

        return AsignacionDTO.from(asignacion);
    }

    @Transactional(readOnly = true)
    public List<AsignacionDTO> listarPorIncidente(Integer incidenteId) {
        if (!incidentes.existsById(incidenteId)) {
            throw new RecursoNoEncontradoException("No existe el incidente con id " + incidenteId);
        }
        return asignaciones.findByIncidenteIdOrderByFechaAsignacionAsc(incidenteId)
                .stream().map(AsignacionDTO::from).toList();
    }
}
