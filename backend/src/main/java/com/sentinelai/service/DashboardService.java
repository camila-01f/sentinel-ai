package com.sentinelai.service;

import com.sentinelai.dto.DashboardDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Indicadores del dashboard calculados directamente en PostgreSQL. */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    private static final String ABIERTO = "e.nombre NOT IN ('Resuelto', 'Cerrado')";

    private final JdbcTemplate jdbc;

    public DashboardService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DashboardDTO indicadores() {
        Map<String, Integer> porEstado = new LinkedHashMap<>();
        jdbc.query("""
                SELECT e.nombre, COUNT(i.id) AS total
                FROM estados e LEFT JOIN incidentes i ON i.estado_id = e.id
                GROUP BY e.nombre, e.orden ORDER BY e.orden
                """, rs -> { porEstado.put(rs.getString("nombre"), rs.getInt("total")); });

        int total = porEstado.values().stream().mapToInt(Integer::intValue).sum();
        int pendientes = porEstado.getOrDefault(EstadosIncidente.REPORTADO, 0);
        int enProceso = porEstado.getOrDefault(EstadosIncidente.ASIGNADO, 0)
                + porEstado.getOrDefault(EstadosIncidente.EN_ATENCION, 0);
        int resueltos = porEstado.getOrDefault(EstadosIncidente.RESUELTO, 0)
                + porEstado.getOrDefault(EstadosIncidente.CERRADO, 0);

        Integer criticos = jdbc.queryForObject("""
                SELECT COUNT(*) FROM incidentes i
                JOIN prioridades p ON p.id = i.prioridad_id
                JOIN estados e ON e.id = i.estado_id
                WHERE p.nivel = 1 AND\s""" + ABIERTO, Integer.class);

        Integer disponibles = jdbc.queryForObject("SELECT COUNT(*) FROM recursos WHERE disponible", Integer.class);
        Integer ocupados = jdbc.queryForObject("SELECT COUNT(*) FROM recursos WHERE NOT disponible", Integer.class);

        Map<String, Integer> porPrioridad = new LinkedHashMap<>();
        jdbc.query("""
                SELECT COALESCE(p.nombre, 'Sin prioridad') AS nombre, COUNT(*) AS total
                FROM incidentes i
                JOIN estados e ON e.id = i.estado_id
                LEFT JOIN prioridades p ON p.id = i.prioridad_id
                WHERE\s""" + ABIERTO + """

                GROUP BY p.nombre, p.nivel ORDER BY p.nivel NULLS LAST
                """, rs -> { porPrioridad.put(rs.getString("nombre"), rs.getInt("total")); });

        Map<String, Integer> porCategoria = new LinkedHashMap<>();
        jdbc.query("""
                SELECT COALESCE(c.nombre, 'Sin categoría') AS nombre, COUNT(*) AS total
                FROM incidentes i
                JOIN estados e ON e.id = i.estado_id
                LEFT JOIN categorias c ON c.id = i.categoria_id
                WHERE\s""" + ABIERTO + """

                GROUP BY c.nombre ORDER BY total DESC, nombre
                """, rs -> { porCategoria.put(rs.getString("nombre"), rs.getInt("total")); });

        // Minutos desde que se reportó el incidente hasta que pasó a "Resuelto" por primera vez.
        BigDecimal promedio = jdbc.queryForObject("""
                SELECT ROUND(AVG(EXTRACT(EPOCH FROM (r.fecha - i.fecha_reporte)) / 60)::numeric, 1)
                FROM incidentes i
                JOIN (SELECT b.incidente_id, MIN(b.fecha) AS fecha
                      FROM bitacora b JOIN estados e ON e.id = b.estado_nuevo_id
                      WHERE e.nombre = 'Resuelto'
                      GROUP BY b.incidente_id) r ON r.incidente_id = i.id
                """, BigDecimal.class);

        return new DashboardDTO(total, pendientes, enProceso, resueltos,
                valor(criticos), valor(disponibles), valor(ocupados),
                porPrioridad, porCategoria, promedio == null ? null : promedio.doubleValue());
    }

    private static int valor(Integer n) {
        return n == null ? 0 : n;
    }
}
