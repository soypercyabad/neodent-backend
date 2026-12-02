package com.neodent.receta.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class RecetaDto {

    private RecetaDto() {}

    public record ItemRequest(
        @NotBlank(message = "El nombre del medicamento es obligatorio")
        @Size(max = 150)
        String medicamento,

        @Size(max = 80)
        String concentracion,

        @Size(max = 60)
        String formaFarmaceutica,

        @Size(max = 100)
        String dosis,

        @Size(max = 80)
        String viaAdministracion,

        @Size(max = 30)
        String tipoAdministracion,

        @Size(max = 100)
        String frecuencia,

        @Size(max = 100)
        String duracion,

        @Size(max = 150)
        String condicionAdministracion,

        @Size(max = 80)
        String dosisMaxima24h,

        @Size(max = 255)
        String observaciones
    ) {}

    public record CrearRequest(
        Long citaId,
        String indicacionesGenerales,
        @NotEmpty(message = "La receta debe incluir al menos un medicamento")
        @Valid
        List<ItemRequest> detalles
    ) {}

    public record ItemResponse(
        Long id,
        String medicamento,
        String concentracion,
        String formaFarmaceutica,
        String dosis,
        String viaAdministracion,
        String tipoAdministracion,
        String frecuencia,
        String duracion,
        String condicionAdministracion,
        String dosisMaxima24h,
        String observaciones
    ) {}

    public record Response(
        Long id,
        String codigoReceta,
        Long pacienteId,
        Long odontologoId,
        String odontologoNombre,
        String numeroColegiatura,
        Long citaId,
        LocalDateTime fecha,
        String indicacionesGenerales,
        List<ItemResponse> detalles
    ) {}
}

