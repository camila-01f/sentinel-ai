package com.sentinelai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CambioEstadoRequest(
        @NotNull(message = "El estado es obligatorio")
        @Positive(message = "El estado no es válido")
        Integer estadoId,

        @Size(max = 500, message = "El comentario admite máximo 500 caracteres")
        String comentario
) { }
