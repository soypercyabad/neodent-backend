package com.neodent.tratamiento.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record CrearPlanTratamientoRequest(
    @NotBlank(message = "El nombre del plan de tratamiento es obligatorio")
    String nombre,
    Long odontogramaId,
    String estado,
    String observaciones,
    @Valid
    List<ItemTratamientoDto> items
) {}

