package com.neodent.cita.dto.request;

import jakarta.validation.constraints.Size;

public record FinalizarAtencionRequest(
    @Size(max = 2000, message = "El diagnóstico no puede superar 2000 caracteres")
    String diagnostico,

    @Size(max = 2000, message = "El procedimiento no puede superar 2000 caracteres")
    String procedimiento,

    @Size(max = 5000, message = "Las indicaciones no pueden superar 5000 caracteres")
    String indicaciones,

    @Size(max = 5000, message = "Las observaciones no pueden superar 5000 caracteres")
    String observaciones,

    Boolean actualizarOdontograma,

    String observacionesOdontograma
) {}

