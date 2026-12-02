package com.neodent.pago.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoResponse(
    Long idPago,
    Long citaId,
    Long pacienteId,
    String pacienteNombre,
    BigDecimal monto,
    String metodoPago,
    String estadoPago,
    String tipoComprobante,
    String numeroComprobante,
    String numeroOperacion,
    String concepto,
    Boolean esAdicional,
    String registradoPorNombre,
    LocalDateTime fechaPago
) {}

