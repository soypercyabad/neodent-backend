package com.neodent.tratamiento.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PlanTratamientoResponse(
    Long id,
    Long pacienteId,
    String pacienteNombre,
    Long odontogramaId,
    Long odontologoId,
    String odontologoNombre,
    String nombre,
    String estado,
    BigDecimal costoTotal,
    String observaciones,
    LocalDateTime fechaCreacion,
    LocalDateTime fechaAceptacion,
    List<ItemTratamientoResponse> items
) {}

