package com.sentinelai.dto;

import com.sentinelai.model.Asignacion;

import java.time.LocalDateTime;

public record AsignacionDTO(
        Integer id,
        Integer incidenteId,
        Integer recursoId,
        String recursoNombre,
        String tipoNombre,
        String asignadoPorNombre,
        LocalDateTime fechaAsignacion,
        LocalDateTime fechaLiberacion,
        boolean activa
) {
    public static AsignacionDTO from(Asignacion a) {
        return new AsignacionDTO(
                a.getId(),
                a.getIncidente().getId(),
                a.getRecurso().getId(),
                a.getRecurso().getNombre(),
                a.getRecurso().getTipoRecurso() == null ? null : a.getRecurso().getTipoRecurso().getNombre(),
                a.getAsignadoPor().getNombre(),
                a.getFechaAsignacion(),
                a.getFechaLiberacion(),
                a.isActiva());
    }
}
