package com.sentinelai.dto;

import java.util.List;

/** La app Android usa procesados, duplicadosOmitidos y mensaje. */
public record SyncResponse(
        int procesados,
        int duplicadosOmitidos,
        int rechazados,
        String mensaje,
        List<SyncResultado> detalle
) { }
