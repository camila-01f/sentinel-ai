package com.sentinelai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Lote de incidentes registrados sin conexión. Cada incidente se valida por separado en el servicio,
 * para que uno inválido no impida guardar los demás.
 */
public record SyncRequest(
        @NotNull(message = "La lista de incidentes es obligatoria")
        @Size(max = 100, message = "Se pueden sincronizar máximo 100 incidentes por solicitud")
        List<IncidenteRequest> incidentes
) { }
