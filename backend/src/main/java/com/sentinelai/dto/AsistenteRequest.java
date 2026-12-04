package com.sentinelai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AsistenteRequest(
    @NotBlank
    @Size(min = 3, max = 500)
    String pregunta
) {}