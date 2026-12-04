package com.sentinelai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AsignacionRequest(
        @NotNull(message = "El incidente es obligatorio")
        @Positive(message = "El incidente no es válido")
        Integer incidenteId,

        @NotNull(message = "El recurso es obligatorio")
        @Positive(message = "El recurso no es válido")
        Integer recursoId,

        @Size(max = 300, message = "Las observaciones admiten máximo 300 caracteres")
        String observaciones
) { }
