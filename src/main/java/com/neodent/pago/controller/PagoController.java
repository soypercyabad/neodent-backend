package com.neodent.pago.controller;

import com.neodent.pago.dto.PagoResponse;
import com.neodent.pago.dto.RegistrarPagoRequest;
import com.neodent.pago.dto.ResumenPagoCitaResponse;
import com.neodent.pago.service.PagoService;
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
@RequestMapping("/api/pagos")
@RequiredArgsConstructor
@Tag(name = "Pagos y Comprobantes", description = "Gestión de cobro en recepción (check-in) y liquidación de citas")
public class PagoController {

    private final PagoService pagoService;

    @Operation(summary = "Registrar cobro de cita (Check-in en recepción o cargos adicionales)")
    @PostMapping("/citas/{citaId}")
    @PreAuthorize("hasAnyRole('RECEPCIONISTA', 'ADMIN')")
    public ResponseEntity<PagoResponse> registrarPago(
        @PathVariable Long citaId,
        @Valid @RequestBody RegistrarPagoRequest request,
        @AuthenticationPrincipal Jwt jwt
    ) {
        Long usuarioId = Long.valueOf(jwt.getSubject());
        PagoResponse response = pagoService.registrarPago(citaId, request, usuarioId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "Consultar resumen financiero y estado de check-in de una cita")
    @GetMapping("/citas/{citaId}/resumen")
    @PreAuthorize("hasAnyRole('RECEPCIONISTA', 'ADMIN', 'ODONTOLOGO', 'PACIENTE')")
    public ResponseEntity<ResumenPagoCitaResponse> obtenerResumenPagoCita(@PathVariable Long citaId) {
        return ResponseEntity.ok(pagoService.obtenerResumenPagoCita(citaId));
    }

    @Operation(summary = "Consultar el detalle de pagos de una cita")
    @GetMapping("/citas/{citaId}")
    @PreAuthorize("hasAnyRole('RECEPCIONISTA', 'ADMIN', 'ODONTOLOGO', 'PACIENTE')")
    public ResponseEntity<List<PagoResponse>> obtenerPagosPorCita(@PathVariable Long citaId) {
        return ResponseEntity.ok(pagoService.obtenerPagosPorCita(citaId));
    }

    @Operation(summary = "Consultar el historial de pagos de un paciente")
    @GetMapping("/pacientes/{pacienteId}")
    @PreAuthorize("hasAnyRole('RECEPCIONISTA', 'ADMIN', 'ODONTOLOGO', 'PACIENTE')")
    public ResponseEntity<List<PagoResponse>> obtenerPagosPorPaciente(@PathVariable Long pacienteId) {
        return ResponseEntity.ok(pagoService.obtenerPagosPorPaciente(pacienteId));
    }
}

