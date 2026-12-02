package com.neodent.tratamiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ItemTratamientoDto(
    Long id,
    Integer servicioId,
    Integer numeroPieza,
    String superficie,
    String diagnostico,
    @NotBlank(message = "El procedimiento sugerido es obligatorio")
    String procedimientoSugerido,
    @NotNull(message = "El precio es obligatorio")
    BigDecimal precio,
    String prioridad,
    String origen,
    String estado,
    Long citaId,
    String observaciones
) {}

