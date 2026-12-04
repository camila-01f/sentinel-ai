package com.sentinelai.dto;

/** Resultado por incidente: CREADO, DUPLICADO o RECHAZADO. */
public record SyncResultado(String uuid, String resultado, Integer incidenteId, String mensaje) { }
