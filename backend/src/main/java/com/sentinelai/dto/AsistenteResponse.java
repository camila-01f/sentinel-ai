package com.sentinelai.dto;

import java.util.List;
import java.util.Map;

public record AsistenteResponse(
    String pregunta,
    String respuesta,
    String intencion,
    String fuente,
    boolean soportada,
    List<Map<String, Object>> datos
) {}