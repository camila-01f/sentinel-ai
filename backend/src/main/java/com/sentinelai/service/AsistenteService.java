package com.sentinelai.service;

import com.sentinelai.dto.AsistenteResponse;
import com.sentinelai.security.UsuarioAutenticado;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.text.Normalizer;
import java.util.List;
import java.util.Map;
import java.util.Locale;

@Service
public class AsistenteService {

    private final JdbcTemplate jdbc;

    public AsistenteService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public AsistenteResponse consultar(
            String pregunta, UsuarioAutenticado usuario) {

        if (usuario == null ||
                !"SUPERVISOR".equals(usuario.rol())) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Solo el supervisor puede consultar el asistente"
            );
        }

        String p = Normalizer.normalize(
                pregunta.toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .replaceAll("[\u00BF?\u00A1!.]", " ").replaceAll("\\s+", " ").trim();

        if (p.contains(" no ") || p.contains("excepto")
                || p.contains("ayer") || p.contains("hoy")
                || p.contains("semana") || p.contains("mes")
                || p.contains("zona") || p.contains("municipio")) {
            return noSoportada(pregunta);
        }

        if (p.matches("cuantos incidentes criticos (hay|estan) abiertos|cuantos incidentes criticos abiertos hay|incidentes criticos abiertos")) {

            return contar(pregunta, "CRITICOS_ABIERTOS",
                "Incidentes criticos abiertos",
                """
                SELECT COUNT(*)
                FROM incidentes i
                JOIN prioridades pr ON pr.id = i.prioridad_id
                JOIN estados e ON e.id = i.estado_id
                WHERE pr.nivel = 1 AND e.orden < 4
                """);
        }

        if (p.matches("cuantos recursos (hay|estan) disponibles|cuantos recursos disponibles hay|recursos disponibles")) {

            return contar(pregunta, "RECURSOS_DISPONIBLES",
                "Recursos disponibles",
                """
                SELECT COUNT(*) FROM recursos
                WHERE disponible = TRUE
                """);
        }

        if (p.matches("cuantos incidentes hay por categoria|incidentes por categoria|distribucion de incidentes por categoria")) {
            return agrupar(pregunta, "POR_CATEGORIA",
                "Distribucion de incidentes por categoria",
                """
                SELECT COALESCE(c.nombre, 'Sin clasificar') AS nombre,
                       COUNT(*) AS total
                FROM incidentes i
                LEFT JOIN categorias c ON c.id = i.categoria_id
                GROUP BY c.nombre
                ORDER BY total DESC, nombre
                """);
        }

        if (p.matches("cuantos incidentes hay por prioridad|incidentes por prioridad|distribucion de incidentes por prioridad")) {
            return agrupar(pregunta, "POR_PRIORIDAD",
                "Distribucion de incidentes por prioridad",
                """
                SELECT COALESCE(pr.nombre, 'Sin clasificar') AS nombre,
                       COUNT(*) AS total
                FROM incidentes i
                LEFT JOIN prioridades pr ON pr.id = i.prioridad_id
                GROUP BY pr.nombre, pr.nivel
                ORDER BY pr.nivel NULLS LAST
                """);
        }

        if (p.matches("cuantos incidentes (hay|estan) resueltos|cuantos incidentes resueltos hay|incidentes resueltos")) {
            return contar(pregunta, "RESUELTOS",
                "Incidentes en estado Resuelto",
                """
                SELECT COUNT(*) FROM incidentes i
                JOIN estados e ON e.id = i.estado_id
                WHERE e.orden = 4
                """);
        }

        if (p.matches("cuantos incidentes (hay|estan) pendientes de atencion|incidentes pendientes de atencion")) {

            return contar(pregunta, "PENDIENTES_ATENCION",
                "Incidentes reportados o asignados",
                """
                SELECT COUNT(*) FROM incidentes i
                JOIN estados e ON e.id = i.estado_id
                WHERE e.orden IN (1, 2)
                """);
        }

        if (p.matches("cuantos incidentes (hay|estan) (abiertos|activos)|cuantos incidentes abiertos hay|incidentes abiertos|incidentes activos")) {

            return contar(pregunta, "ABIERTOS",
                "Incidentes abiertos",
                """
                SELECT COUNT(*) FROM incidentes i
                JOIN estados e ON e.id = i.estado_id
                WHERE e.orden < 4
                """);
        }

        if (p.matches("cuantos incidentes hay|total de incidentes|cuantos incidentes hay registrados")) {
            return contar(pregunta, "TOTAL_INCIDENTES",
                "Total de incidentes registrados",
                "SELECT COUNT(*) FROM incidentes");
        }

        return noSoportada(pregunta);
    }

    private AsistenteResponse contar(
            String pregunta, String intencion,
            String etiqueta, String sql) {

        Long total = jdbc.queryForObject(sql, Long.class);

        return new AsistenteResponse(
            pregunta,
            etiqueta + ": " + total,
            intencion,
            "POSTGRESQL",
            true,
            List.of(Map.of("nombre", etiqueta, "total", total))
        );
    }

    private AsistenteResponse agrupar(
            String pregunta, String intencion,
            String etiqueta, String sql) {

        List<Map<String, Object>> datos = jdbc.queryForList(sql);
        StringBuilder respuesta = new StringBuilder(etiqueta);

        if (datos.isEmpty()) {
            respuesta.append(": sin registros.");
        }

        for (Map<String, Object> fila : datos) {
            respuesta.append("\n")
                .append(fila.get("nombre"))
                .append(": ")
                .append(fila.get("total"));
        }

        return new AsistenteResponse(
            pregunta, respuesta.toString(),
            intencion, "POSTGRESQL", true, datos
        );
    }

    private AsistenteResponse noSoportada(String pregunta) {
        return new AsistenteResponse(
            pregunta,
            "No puedo responder esa consulta. Pregunta por incidentes "
            + "criticos abiertos, categorias, prioridades, recursos "
            + "disponibles, incidentes resueltos o pendientes de atencion.",
            "NO_SOPORTADA",
            "REGLAS",
            false,
            List.of()
        );
    }
}