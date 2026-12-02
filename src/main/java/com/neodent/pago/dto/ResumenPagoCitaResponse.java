package com.neodent.pago.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumenPagoCitaResponse(
    Long citaId,
    BigDecimal costoServicio,
    BigDecimal totalPagado,
    BigDecimal saldoPendiente,
    boolean checkInRealizado,
    String estadoPagoCita, // PENDIENTE_PAGO, PAGADO_CHECKIN, PAGADO_TOTAL, CON_SALDO_PENDIENTE
    List<PagoResponse> pagos
) {}

