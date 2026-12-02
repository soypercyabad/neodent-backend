package com.neodent.pago.service;

import com.neodent.cita.model.Cita;
import com.neodent.cita.model.EstadoCita;
import com.neodent.cita.model.HistorialCita;
import com.neodent.cita.repository.CitaRepository;
import com.neodent.cita.repository.EstadoCitaRepository;
import com.neodent.cita.repository.HistorialCitaRepository;
import com.neodent.shared.exception.ResourceNotFoundException;
import com.neodent.pago.dto.PagoResponse;
import com.neodent.pago.dto.RegistrarPagoRequest;
import com.neodent.pago.dto.ResumenPagoCitaResponse;
import com.neodent.pago.model.Pago;
import com.neodent.pago.repository.PagoRepository;
import com.neodent.shared.constants.AppConstants;
import com.neodent.tratamiento.model.ItemTratamiento;
import com.neodent.tratamiento.repository.ItemTratamientoRepository;
import com.neodent.usuario.model.Usuario;
import com.neodent.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PagoService {

    private final PagoRepository pagoRepository;
    private final CitaRepository citaRepository;
    private final UsuarioRepository usuarioRepository;
    private final EstadoCitaRepository estadoCitaRepository;
    private final HistorialCitaRepository historialCitaRepository;
    private final ItemTratamientoRepository itemTratamientoRepository;

    @Transactional
    public PagoResponse registrarPago(Long citaId, RegistrarPagoRequest request, Long usuarioId) {
        Cita cita = citaRepository.findById(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada con ID: " + citaId));

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

        boolean esPrimerPago = pagoRepository.findByCitaIdOrderByFechaPagoDesc(citaId).isEmpty();
        boolean esAdicional = Boolean.TRUE.equals(request.esAdicional());

        Pago pago = new Pago();
        pago.setCita(cita);
        pago.setPaciente(cita.getPaciente());
        pago.setMonto(request.monto());
        pago.setMetodoPago(request.metodoPago());
        pago.setEstadoPago("PAGADO");
        pago.setIdEstadoPago(2); // 2 = PAGADO en tabla estado_pago
        int medioId = "YAPE".equalsIgnoreCase(request.metodoPago()) ? 1 : 2; // 1 = YAPE_QR, 2 = EFECTIVO
        pago.setIdMedioPago(medioId);
        pago.setTipoComprobante(request.tipoComprobante());
        pago.setNumeroOperacion(request.numeroOperacion());
        pago.setCodigoOperacion(request.numeroOperacion());
        String conceptoStr = request.concepto() != null && !request.concepto().isBlank()
            ? request.concepto()
            : (esAdicional ? "Cobro adicional de atención" : "Cobro de atención / Check-in");
        pago.setConcepto(conceptoStr);
        pago.setObservacion(conceptoStr);
        pago.setEsAdicional(esAdicional);
        pago.setUsuario(usuario);
        pago.setRegistradoPor(usuario);
        pago.setFechaPago(LocalDateTime.now());

        Pago guardado = pagoRepository.save(pago);

        // Generar correlativo de comprobante
        String prefijo = "FACTURA".equalsIgnoreCase(guardado.getTipoComprobante()) ? "F001-" : "B001-";
        guardado.setNumeroComprobante(prefijo + String.format("%06d", guardado.getId()));
        final Pago pagoFinal = pagoRepository.save(guardado);

        // Si la cita estaba en PROGRAMADA y es el primer pago (Check-in), pasarla automáticamente a CONFIRMADA
        if (AppConstants.EstadosCita.PROGRAMADA.equals(cita.getEstado().getNombre())) {
            estadoCitaRepository.findByNombreAndActivoTrue(AppConstants.EstadosCita.CONFIRMADA)
                .ifPresent(estadoConfirmada -> {
                    EstadoCita estadoAnterior = cita.getEstado();
                    cita.setEstado(estadoConfirmada);
                    cita.setConfirmadaEn(LocalDateTime.now());
                    citaRepository.save(cita);

                    HistorialCita historial = new HistorialCita();
                    historial.setCita(cita);
                    historial.setUsuario(usuario);
                    historial.setAccion(AppConstants.AccionesHistorialCita.CONFIRMADA);
                    historial.setEstadoAnterior(estadoAnterior);
                    historial.setEstadoNuevo(estadoConfirmada);
                    historial.setMotivo("Check-in completado con cobro previo en recepción de S/ " + pagoFinal.getMonto());
                    historialCitaRepository.save(historial);
                });
        }

        log.info("Pago ID {} registrado exitosamente para la cita ID {}, monto: S/ {}",
            pagoFinal.getId(), citaId, pagoFinal.getMonto());

        return mapToResponse(pagoFinal);
    }

    @Transactional(readOnly = true)
    public ResumenPagoCitaResponse obtenerResumenPagoCita(Long citaId) {
        Cita cita = citaRepository.findById(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada con ID: " + citaId));

        List<Pago> pagos = pagoRepository.findByCitaIdOrderByFechaPagoDesc(citaId);
        List<PagoResponse> pagosResponse = pagos.stream().map(this::mapToResponse).toList();

        BigDecimal costoBaseServicio = cita.getServicioSolicitado() != null && cita.getServicioSolicitado().getPrecioReferencial() != null
            ? cita.getServicioSolicitado().getPrecioReferencial()
            : BigDecimal.ZERO;

        BigDecimal costoProcedimientosRealizados = itemTratamientoRepository.findByCitaId(citaId).stream()
            .filter(it -> "REALIZADO".equalsIgnoreCase(it.getEstado()) && it.getPrecio() != null)
            .map(ItemTratamiento::getPrecio)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal costoServicio = costoBaseServicio.add(costoProcedimientosRealizados);

        BigDecimal totalPagado = pagos.stream()
            .filter(p -> "PAGADO".equalsIgnoreCase(p.getEstadoPago()))
            .map(Pago::getMonto)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal saldoPendiente = costoServicio.subtract(totalPagado);
        if (saldoPendiente.compareTo(BigDecimal.ZERO) < 0) {
            saldoPendiente = BigDecimal.ZERO;
        }

        boolean checkInRealizado = !pagos.isEmpty();
        String estadoPagoCita;
        if (totalPagado.compareTo(BigDecimal.ZERO) == 0) {
            estadoPagoCita = "PENDIENTE_PAGO";
        } else if (saldoPendiente.compareTo(BigDecimal.ZERO) == 0) {
            estadoPagoCita = "PAGADO_TOTAL";
        } else {
            estadoPagoCita = "CON_SALDO_PENDIENTE";
        }

        return new ResumenPagoCitaResponse(
            citaId,
            costoServicio,
            totalPagado,
            saldoPendiente,
            checkInRealizado,
            estadoPagoCita,
            pagosResponse
        );
    }

    @Transactional(readOnly = true)
    public List<PagoResponse> obtenerPagosPorCita(Long citaId) {
        return pagoRepository.findByCitaIdOrderByFechaPagoDesc(citaId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PagoResponse> obtenerPagosPorPaciente(Long pacienteId) {
        return pagoRepository.findByPacienteIdOrderByFechaPagoDesc(pacienteId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    private PagoResponse mapToResponse(Pago pago) {
        String pacienteNombre = pago.getPaciente() != null
            ? (pago.getPaciente().getNombres() + " " + pago.getPaciente().getApellidoPaterno())
            : "Paciente";

        String registradoPorNombre = pago.getRegistradoPor() != null
            ? (pago.getRegistradoPor().getAliasInterno() != null ? pago.getRegistradoPor().getAliasInterno() : pago.getRegistradoPor().getCorreo())
            : "Sistema";

        return new PagoResponse(
            pago.getId(),
            pago.getCita().getId(),
            pago.getPaciente().getId(),
            pacienteNombre,
            pago.getMonto(),
            pago.getMetodoPago(),
            pago.getEstadoPago(),
            pago.getTipoComprobante(),
            pago.getNumeroComprobante(),
            pago.getNumeroOperacion(),
            pago.getConcepto(),
            pago.getEsAdicional(),
            registradoPorNombre,
            pago.getFechaPago()
        );
    }
}
