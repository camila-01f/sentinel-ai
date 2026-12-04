package com.sentinelai.service;

import com.sentinelai.dto.BitacoraDTO;
import com.sentinelai.dto.CambioEstadoRequest;
import com.sentinelai.dto.IncidenteDTO;
import com.sentinelai.exception.ConflictoException;
import com.sentinelai.exception.PermisoDenegadoException;
import com.sentinelai.exception.RecursoNoEncontradoException;
import com.sentinelai.exception.SolicitudInvalidaException;
import com.sentinelai.model.*;
import com.sentinelai.repository.*;
import com.sentinelai.security.UsuarioAutenticado;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Cambios de estado de los incidentes y consulta de su bitácora. */
@Service
@Transactional
public class SeguimientoService {

    private final IncidenteRepository incidentes;
    private final EstadoRepository estados;
    private final AsignacionRepository asignaciones;
    private final UsuarioRepository usuarios;
    private final BitacoraRepository bitacora;

    public SeguimientoService(IncidenteRepository incidentes, EstadoRepository estados,
                              AsignacionRepository asignaciones, UsuarioRepository usuarios,
                              BitacoraRepository bitacora) {
        this.incidentes = incidentes;
        this.estados = estados;
        this.asignaciones = asignaciones;
        this.usuarios = usuarios;
        this.bitacora = bitacora;
    }

    /**
     * Reglas:
     *  - Solo se avanza al estado siguiente: Reportado → Asignado → En atención → Resuelto → Cerrado.
     *  - Para pasar a "Asignado" debe existir un recurso asignado.
     *  - Al pasar a "Resuelto" se liberan los recursos asignados.
     *  - Solo el SUPERVISOR puede cerrar un incidente.
     *  - Cada cambio queda en la bitácora con usuario, fecha y comentario.
     */
    public IncidenteDTO cambiarEstado(Integer incidenteId, CambioEstadoRequest request, UsuarioAutenticado autenticado) {
        Incidente incidente = buscar(incidenteId);
        Estado actual = incidente.getEstado();
        Estado destino = estados.findById(request.estadoId())
                .orElseThrow(() -> new SolicitudInvalidaException("No existe el estado con id " + request.estadoId()));

        if (EstadosIncidente.CERRADO.equalsIgnoreCase(actual.getNombre())) {
            throw new ConflictoException("El incidente está cerrado y ya no se puede modificar");
        }
        if (actual.getId().equals(destino.getId())) {
            throw new ConflictoException("El incidente ya está en estado " + actual.getNombre());
        }
        if (destino.getOrden() != actual.getOrden() + 1) {
            throw new ConflictoException("Cambio no permitido de " + actual.getNombre() + " a " + destino.getNombre()
                    + ". Los estados siguen el orden: " + EstadosIncidente.ORDEN);
        }
        if (EstadosIncidente.ASIGNADO.equalsIgnoreCase(destino.getNombre())
                && !asignaciones.existsByIncidenteIdAndFechaLiberacionIsNull(incidenteId)) {
            throw new ConflictoException("Primero asigna un recurso al incidente para pasarlo a Asignado");
        }
        if (EstadosIncidente.CERRADO.equalsIgnoreCase(destino.getNombre())
                && !"SUPERVISOR".equalsIgnoreCase(autenticado.rol())) {
            throw new PermisoDenegadoException("Solo el supervisor puede cerrar un incidente");
        }

        Usuario usuario = usuarios.findById(autenticado.id())
                .orElseThrow(() -> new SolicitudInvalidaException("El usuario del token ya no existe"));

        String comentario = (request.comentario() == null || request.comentario().isBlank())
                ? "Cambio de estado a " + destino.getNombre() : request.comentario().trim();

        if (EstadosIncidente.RESUELTO.equalsIgnoreCase(destino.getNombre())) {
            List<Asignacion> activas = asignaciones.findByIncidenteIdAndFechaLiberacionIsNull(incidenteId);
            activas.forEach(Asignacion::liberar);
            if (!activas.isEmpty()) {
                comentario += " (recursos liberados: " + activas.size() + ")";
            }
        }

        incidente.setEstado(destino);
        bitacora.save(new Bitacora(incidente, usuario, actual, destino, comentario));
        return IncidenteDTO.from(incidente);
    }

    @Transactional(readOnly = true)
    public List<BitacoraDTO> bitacora(Integer incidenteId) {
        if (!incidentes.existsById(incidenteId)) {
            throw new RecursoNoEncontradoException("No existe el incidente con id " + incidenteId);
        }
        return bitacora.findByIncidenteIdOrderByFechaAscIdAsc(incidenteId).stream().map(BitacoraDTO::from).toList();
    }

    private Incidente buscar(Integer id) {
        return incidentes.findConDetalleById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el incidente con id " + id));
    }
}
