package com.neodent.tratamiento.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ItemTratamientoResponse(
    Long id,
    Long planTratamientoId,
    Integer servicioId,
    String servicioNombre,
    Integer numeroPieza,
    String superficie,
    String diagnostico,
    String procedimientoSugerido,
    BigDecimal precio,
    String prioridad,
    String origen,
    String estado,
    Long citaId,
    String observaciones,
    LocalDateTime fechaRealizacion
) {}

