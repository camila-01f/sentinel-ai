package com.sentinelai.dto;

import java.util.Map;

/**
 * Indicadores del dashboard. Los primeros seis campos son los que muestra la app Android;
 * el resto completa la historia HU-10 (por prioridad, por categoría y tiempo promedio).
 */
public record DashboardDTO(
        int totalIncidentes,
        int pendientes,
        int enProceso,
        int resueltos,
        int criticos,
        int recursosDisponibles,
        int recursosOcupados,
        Map<String, Integer> abiertosPorPrioridad,
        Map<String, Integer> abiertosPorCategoria,
        Double tiempoPromedioAtencionMinutos
) { }
