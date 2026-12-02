package com.neodent.tratamiento.controller;

import com.neodent.tratamiento.dto.*;
import com.neodent.tratamiento.service.TratamientoService;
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
@RequestMapping("/api/pacientes/{pacienteId}/tratamientos")
@RequiredArgsConstructor
@Tag(name = "Planes de Tratamiento", description = "Gestión de presupuestos y planes de tratamiento derivados del odontograma")
public class TratamientoController {

    private final TratamientoService tratamientoService;

    @Operation(summary = "Listar planes de tratamiento del paciente")
    @GetMapping
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<List<PlanTratamientoResponse>> listarPlanes(@PathVariable Long pacienteId) {
        return ResponseEntity.ok(tratamientoService.obtenerPlanesPorPaciente(pacienteId));
    }

    @Operation(summary = "Obtener detalle de un plan de tratamiento")
    @GetMapping("/{planId}")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN', 'RECEPCIONISTA', 'PACIENTE')")
    public ResponseEntity<PlanTratamientoResponse> obtenerPlan(
        @PathVariable Long pacienteId,
        @PathVariable Long planId
    ) {
        return ResponseEntity.ok(tratamientoService.obtenerPlanPorId(planId));
    }

    @Operation(summary = "Crear o actualizar un plan de tratamiento")
    @PostMapping
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN')")
    public ResponseEntity<PlanTratamientoResponse> crearPlan(
        @PathVariable Long pacienteId,
        @Valid @RequestBody CrearPlanTratamientoRequest req,
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long usuarioId = jwt != null ? Long.valueOf(jwt.getSubject()) : null;
        PlanTratamientoResponse response = tratamientoService.crearOActualizarPlan(pacienteId, req, usuarioId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Generar plan de tratamiento automáticamente desde un odontograma")
    @PostMapping("/desde-odontograma/{odontogramaId}")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN')")
    public ResponseEntity<PlanTratamientoResponse> generarDesdeOdontograma(
        @PathVariable Long pacienteId,
        @PathVariable Long odontogramaId,
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long usuarioId = jwt != null ? Long.valueOf(jwt.getSubject()) : null;
        PlanTratamientoResponse response = tratamientoService.generarDesdeOdontograma(pacienteId, odontogramaId, usuarioId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Actualizar estado de un ítem de tratamiento")
    @PutMapping("/items/{itemId}/estado")
    @PreAuthorize("hasAnyRole('ODONTOLOGO', 'ADMIN')")
    public ResponseEntity<ItemTratamientoResponse> actualizarEstadoItem(
        @PathVariable Long pacienteId,
        @PathVariable Long itemId,
        @Valid @RequestBody ActualizarEstadoItemRequest req
    ) {
        return ResponseEntity.ok(tratamientoService.cambiarEstadoItem(itemId, req));
    }
}

