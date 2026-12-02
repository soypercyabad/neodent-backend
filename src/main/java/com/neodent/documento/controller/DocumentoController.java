package com.neodent.documento.controller;

import com.neodent.documento.dto.DocumentoResponse;
import com.neodent.documento.service.DocumentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/documentos")
@RequiredArgsConstructor
@Tag(name = "Documentos y Radiografías", description = "Gestión de radiografías, tomografías y estudios en Cloudflare R2")
public class DocumentoController {

    private final DocumentoService documentoService;

    @Operation(summary = "Subir radiografía o documento clínico a Cloudflare R2")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<DocumentoResponse> subirDocumento(
        @PathVariable Long pacienteId,
        @RequestParam("archivo") MultipartFile archivo,
        @RequestParam(value = "tipoDocumento", defaultValue = "RADIOGRAFIA_PANORAMICA") String tipoDocumento,
        @RequestParam(value = "citaId", required = false) Long citaId,
        @RequestParam(value = "visiblePaciente", defaultValue = "false") Boolean visiblePaciente,
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long usuarioId = Long.valueOf(jwt.getSubject());
        DocumentoResponse response = documentoService.subirDocumento(
            pacienteId,
            citaId,
            tipoDocumento,
            visiblePaciente,
            archivo,
            usuarioId
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Listar radiografías y documentos del paciente")
    @GetMapping
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<List<DocumentoResponse>> listarDocumentos(@PathVariable Long pacienteId) {
        return ResponseEntity.ok(documentoService.listarPorPaciente(pacienteId));
    }

    @Operation(summary = "Listar documentos adjuntos a una cita específica")
    @GetMapping("/cita/{citaId}")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<List<DocumentoResponse>> listarDocumentosPorCita(
        @PathVariable Long pacienteId,
        @PathVariable Long citaId
    ) {
        return ResponseEntity.ok(documentoService.listarPorCita(citaId));
    }

    @Operation(summary = "Eliminar radiografía o documento")
    @DeleteMapping("/{documentoId}")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN')")
    public ResponseEntity<Void> eliminarDocumento(
        @PathVariable Long pacienteId,
        @PathVariable Long documentoId
    ) {
        documentoService.eliminarDocumento(documentoId);
        return ResponseEntity.noContent().build();
    }
}

