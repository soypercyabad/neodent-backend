package com.neodent.tratamiento.dto;

import jakarta.validation.constraints.NotBlank;

public record ActualizarEstadoItemRequest(
    @NotBlank(message = "El estado es obligatorio")
    String estado,
    Long citaId
) {}

