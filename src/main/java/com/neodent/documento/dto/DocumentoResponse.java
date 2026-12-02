package com.neodent.documento.dto;

import java.time.LocalDateTime;

public record DocumentoResponse(
    Long id,
    Long pacienteId,
    String pacienteNombre,
    Long citaId,
    String claveAlmacenamiento,
    String nombreOriginal,
    String tipoMime,
    String tipoDocumento,
    Long tamanoBytes,
    Boolean visiblePaciente,
    String urlDescarga,
    String subidoPorNombre,
    LocalDateTime fechaCreacion
) {}

