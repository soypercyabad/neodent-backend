package com.neodent.receta.controller;

import com.neodent.receta.dto.RecetaDto;
import com.neodent.receta.service.RecetaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pacientes/{pacienteId}/recetas")
@RequiredArgsConstructor
@Tag(name = "Recetas Odontológicas", description = "Emisión y consulta de recetas médicas vinculadas a pacientes y citas")
public class RecetaController {

    private final RecetaService recetaService;

    @Operation(summary = "Emitir receta médica para un paciente")
    @PostMapping
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN')")
    public ResponseEntity<RecetaDto.Response> crearReceta(
        @PathVariable Long pacienteId,
        @Valid @RequestBody RecetaDto.CrearRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long usuarioId = Long.valueOf(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(recetaService.crearReceta(pacienteId, request, usuarioId));
    }

    @Operation(summary = "Listar recetas emitidas al paciente")
    @GetMapping
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<List<RecetaDto.Response>> listarPorPaciente(@PathVariable Long pacienteId) {
        return ResponseEntity.ok(recetaService.listarPorPaciente(pacienteId));
    }

    @Operation(summary = "Listar recetas emitidas en una cita específica")
    @GetMapping("/cita/{citaId}")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<List<RecetaDto.Response>> listarPorCita(
        @PathVariable Long pacienteId,
        @PathVariable Long citaId
    ) {
        return ResponseEntity.ok(recetaService.listarPorCita(citaId));
    }
}

