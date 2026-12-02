package com.neodent.tratamiento.service;

import com.neodent.cita.model.Cita;
import com.neodent.cita.repository.CitaRepository;
import com.neodent.odontograma.model.CondicionOdontograma;
import com.neodent.odontograma.model.Odontograma;
import com.neodent.odontograma.model.OdontogramaDetalle;
import com.neodent.odontograma.repository.OdontogramaDetalleRepository;
import com.neodent.odontograma.repository.OdontogramaRepository;
import com.neodent.odontologo.model.Odontologo;
import com.neodent.odontologo.repository.OdontologoRepository;
import com.neodent.paciente.model.Paciente;
import com.neodent.paciente.repository.PacienteRepository;
import com.neodent.servicio.model.Servicio;
import com.neodent.servicio.repository.ServicioRepository;
import com.neodent.shared.exception.ResourceNotFoundException;
import com.neodent.tratamiento.dto.*;
import com.neodent.tratamiento.model.ItemTratamiento;
import com.neodent.tratamiento.model.PlanTratamiento;
import com.neodent.tratamiento.repository.ItemTratamientoRepository;
import com.neodent.tratamiento.repository.PlanTratamientoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TratamientoService {

    private final PlanTratamientoRepository planTratamientoRepository;
    private final ItemTratamientoRepository itemTratamientoRepository;
    private final PacienteRepository pacienteRepository;
    private final OdontogramaRepository odontogramaRepository;
    private final OdontogramaDetalleRepository odontogramaDetalleRepository;
    private final OdontologoRepository odontologoRepository;
    private final ServicioRepository servicioRepository;
    private final CitaRepository citaRepository;

    @Transactional(readOnly = true)
    public List<PlanTratamientoResponse> obtenerPlanesPorPaciente(Long pacienteId) {
        return planTratamientoRepository.findByPacienteIdOrderByFechaCreacionDesc(pacienteId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public PlanTratamientoResponse obtenerPlanPorId(Long planId) {
        PlanTratamiento plan = planTratamientoRepository.findById(planId)
            .orElseThrow(() -> new ResourceNotFoundException("Plan de tratamiento no encontrado con ID: " + planId));
        return mapToResponse(plan);
    }

    @Transactional
    public PlanTratamientoResponse crearOActualizarPlan(Long pacienteId, CrearPlanTratamientoRequest req, Long usuarioId) {
        Paciente paciente = pacienteRepository.findById(pacienteId)
            .orElseThrow(() -> new ResourceNotFoundException("Paciente no encontrado con ID: " + pacienteId));

        Odontologo odontologo = usuarioId != null
            ? odontologoRepository.findByPersonalUsuarioId(usuarioId).orElse(null)
            : null;

        Odontograma odontograma = req.odontogramaId() != null
            ? odontogramaRepository.findById(req.odontogramaId()).orElse(null)
            : null;

        PlanTratamiento plan = new PlanTratamiento();
        plan.setPaciente(paciente);
        plan.setOdontograma(odontograma);
        plan.setOdontologo(odontologo != null ? odontologo : (odontograma != null ? odontograma.getOdontologo() : null));
        plan.setNombre(req.nombre());
        plan.setEstado(req.estado() != null && !req.estado().isBlank() ? req.estado().toUpperCase() : "PROPUESTO");
        plan.setObservaciones(req.observaciones());
        plan.setFechaCreacion(LocalDateTime.now());

        if ("ACEPTADO".equalsIgnoreCase(plan.getEstado())) {
            plan.setFechaAceptacion(LocalDateTime.now());
        }

        List<ItemTratamiento> items = new ArrayList<>();
        if (req.items() != null) {
            for (ItemTratamientoDto dto : req.items()) {
                ItemTratamiento item = new ItemTratamiento();
                item.setPlanTratamiento(plan);
                if (dto.servicioId() != null) {
                    item.setServicio(servicioRepository.findById(dto.servicioId()).orElse(null));
                }
                item.setNumeroPieza(dto.numeroPieza());
                item.setSuperficie(dto.superficie());
                item.setDiagnostico(dto.diagnostico());
                item.setProcedimientoSugerido(dto.procedimientoSugerido());
                item.setPrecio(dto.precio() != null ? dto.precio() : BigDecimal.ZERO);
                item.setPrioridad(dto.prioridad() != null && !dto.prioridad().isBlank() ? dto.prioridad().toUpperCase() : "MEDIA");
                item.setOrigen(dto.origen() != null && !dto.origen().isBlank()
                    ? dto.origen().toUpperCase()
                    : (dto.numeroPieza() != null ? "ODONTOGRAMA" : "MANUAL"));
                item.setEstado(dto.estado() != null && !dto.estado().isBlank() ? dto.estado().toUpperCase() : "PRESUPUESTADO");
                item.setObservaciones(dto.observaciones());

                if (dto.citaId() != null) {
                    item.setCita(citaRepository.findById(dto.citaId()).orElse(null));
                }
                if ("REALIZADO".equalsIgnoreCase(item.getEstado())) {
                    item.setFechaRealizacion(LocalDateTime.now());
                }
                items.add(item);
            }
        }

        plan.setItems(items);
        plan.recalcularTotal();

        PlanTratamiento guardado = planTratamientoRepository.save(plan);
        log.info("Plan de tratamiento ID {} guardado para paciente ID {}", guardado.getId(), pacienteId);

        return mapToResponse(guardado);
    }

    @Transactional
    public PlanTratamientoResponse generarDesdeOdontograma(Long pacienteId, Long odontogramaId, Long usuarioId) {
        Paciente paciente = pacienteRepository.findById(pacienteId)
            .orElseThrow(() -> new ResourceNotFoundException("Paciente no encontrado con ID: " + pacienteId));

        Odontograma odontograma = odontogramaRepository.findById(odontogramaId)
            .orElseThrow(() -> new ResourceNotFoundException("Odontograma no encontrado con ID: " + odontogramaId));

        List<OdontogramaDetalle> detalles = odontogramaDetalleRepository.findByOdontogramaId(odontogramaId);

        PlanTratamiento plan = new PlanTratamiento();
        plan.setPaciente(paciente);
        plan.setOdontograma(odontograma);
        plan.setOdontologo(odontograma.getOdontologo());
        plan.setNombre("Plan derivado de Odontograma #" + odontograma.getId());
        plan.setEstado("PROPUESTO");
        plan.setObservaciones("Generado automáticamente a partir de los hallazgos patológicos del odontograma.");
        plan.setFechaCreacion(LocalDateTime.now());

        List<ItemTratamiento> items = new ArrayList<>();

        for (OdontogramaDetalle det : detalles) {
            CondicionOdontograma cond = det.getCondicion();
            String codigo = cond != null && cond.getCodigo() != null ? cond.getCodigo().toUpperCase() : "";

            // Omitir piezas sanas o ausentes
            if ("SANO".equals(codigo) || "AUSENTE".equals(codigo)) {
                continue;
            }

            ItemTratamiento item = new ItemTratamiento();
            item.setPlanTratamiento(plan);
            item.setNumeroPieza(det.getNumeroPieza() != null ? det.getNumeroPieza().intValue() : null);
            item.setSuperficie(det.getSuperficie() != null && !det.getSuperficie().isBlank() ? det.getSuperficie() : "Toda la pieza");
            item.setDiagnostico(cond != null ? cond.getNombre() : "Hallazgo odontológico");

            // Sugerir procedimiento y tarifa estimada según condición
            TarifaSugerida tarifa = estimarTarifa(codigo, cond != null ? cond.getNombre() : "");
            item.setProcedimientoSugerido(tarifa.procedimiento());
            item.setPrecio(tarifa.precio());
            item.setPrioridad("MEDIA");
            item.setOrigen("ODONTOGRAMA");
            item.setEstado("PRESUPUESTADO");
            item.setObservaciones(det.getObservacion());

            items.add(item);
        }

        plan.setItems(items);
        plan.recalcularTotal();

        PlanTratamiento guardado = planTratamientoRepository.save(plan);
        log.info("Plan de tratamiento ID {} generado automáticamente con {} ítems desde odontograma {}",
            guardado.getId(), items.size(), odontogramaId);

        return mapToResponse(guardado);
    }

    @Transactional
    public ItemTratamientoResponse cambiarEstadoItem(Long itemId, ActualizarEstadoItemRequest req) {
        ItemTratamiento item = itemTratamientoRepository.findById(itemId)
            .orElseThrow(() -> new ResourceNotFoundException("Ítem de tratamiento no encontrado con ID: " + itemId));

        item.setEstado(req.estado().toUpperCase());
        if ("REALIZADO".equalsIgnoreCase(item.getEstado())) {
            item.setFechaRealizacion(LocalDateTime.now());
        } else {
            item.setFechaRealizacion(null);
        }

        if (req.citaId() != null) {
            Cita cita = citaRepository.findById(req.citaId()).orElse(null);
            item.setCita(cita);
        }

        ItemTratamiento guardado = itemTratamientoRepository.save(item);

        // Verificar si todos los ítems del plan están completados
        PlanTratamiento plan = guardado.getPlanTratamiento();
        if (plan != null && plan.getItems() != null && !plan.getItems().isEmpty()) {
            boolean todosRealizados = plan.getItems().stream()
                .allMatch(i -> "REALIZADO".equalsIgnoreCase(i.getEstado()) || "CANCELADO".equalsIgnoreCase(i.getEstado()));
            if (todosRealizados) {
                plan.setEstado("FINALIZADO");
                planTratamientoRepository.save(plan);
            } else if ("PROPUESTO".equalsIgnoreCase(plan.getEstado())) {
                plan.setEstado("EN_PROCESO");
                planTratamientoRepository.save(plan);
            }
        }

        return mapItemToResponse(guardado);
    }

    @Transactional
    public void marcarRealizadosPorCita(Long citaId) {
        List<ItemTratamiento> items = itemTratamientoRepository.findByCitaId(citaId);
        for (ItemTratamiento item : items) {
            if ("PRESUPUESTADO".equalsIgnoreCase(item.getEstado())) {
                continue;
            }
            item.setEstado("REALIZADO");
            item.setFechaRealizacion(LocalDateTime.now());
            itemTratamientoRepository.save(item);

            PlanTratamiento plan = item.getPlanTratamiento();
            if (plan != null && plan.getItems() != null) {
                boolean todos = plan.getItems().stream()
                    .allMatch(i -> "REALIZADO".equalsIgnoreCase(i.getEstado()) || "CANCELADO".equalsIgnoreCase(i.getEstado()));
                if (todos) {
                    plan.setEstado("FINALIZADO");
                    planTratamientoRepository.save(plan);
                }
            }
        }
    }

    private TarifaSugerida estimarTarifa(String codigo, String nombreCondicion) {
        if (codigo.contains("CARIES")) {
            return new TarifaSugerida("Restauración con resina compuesta (Curación)", new BigDecimal("90.00"));
        } else if (codigo.contains("FRACTURA")) {
            return new TarifaSugerida("Reconstrucción estética / Corona dental", new BigDecimal("180.00"));
        } else if (codigo.contains("ENDODONCIA") || codigo.contains("PULPAR")) {
            return new TarifaSugerida("Tratamiento de conducto (Endodoncia)", new BigDecimal("250.00"));
        } else if (codigo.contains("PERIODONT") || codigo.contains("CALCULO") || codigo.contains("SARRO")) {
            return new TarifaSugerida("Profilaxis profunda y destartraje", new BigDecimal("120.00"));
        } else if (codigo.contains("EXTRACCION") || codigo.contains("RESTO")) {
            return new TarifaSugerida("Exodoncia / Extracción dental", new BigDecimal("80.00"));
        } else {
            return new TarifaSugerida("Tratamiento odontológico (" + nombreCondicion + ")", new BigDecimal("100.00"));
        }
    }

    private record TarifaSugerida(String procedimiento, BigDecimal precio) {}

    private PlanTratamientoResponse mapToResponse(PlanTratamiento plan) {
        String pacienteNombre = plan.getPaciente() != null
            ? (plan.getPaciente().getNombres() + " " + plan.getPaciente().getApellidoPaterno())
            : "Paciente";

        String odontologoNombre = plan.getOdontologo() != null && plan.getOdontologo().getPersonal() != null
            ? (plan.getOdontologo().getPersonal().getNombres() + " " + plan.getOdontologo().getPersonal().getApellidoPaterno())
            : (plan.getOdontologo() != null ? "Dr(a). Odontólogo" : "No asignado");

        List<ItemTratamientoResponse> itemsResponse = plan.getItems() != null
            ? plan.getItems().stream().map(this::mapItemToResponse).toList()
            : List.of();

        return new PlanTratamientoResponse(
            plan.getId(),
            plan.getPaciente().getId(),
            pacienteNombre,
            plan.getOdontograma() != null ? plan.getOdontograma().getId() : null,
            plan.getOdontologo() != null ? plan.getOdontologo().getId() : null,
            odontologoNombre,
            plan.getNombre(),
            plan.getEstado(),
            plan.getCostoTotal(),
            plan.getObservaciones(),
            plan.getFechaCreacion(),
            plan.getFechaAceptacion(),
            itemsResponse
        );
    }

    private ItemTratamientoResponse mapItemToResponse(ItemTratamiento item) {
        String servicioNombre = item.getServicio() != null ? item.getServicio().getNombre() : null;
        Integer servicioId = item.getServicio() != null ? item.getServicio().getId() : null;
        Long citaId = item.getCita() != null ? item.getCita().getId() : null;

        return new ItemTratamientoResponse(
            item.getId(),
            item.getPlanTratamiento() != null ? item.getPlanTratamiento().getId() : null,
            servicioId,
            servicioNombre,
            item.getNumeroPieza(),
            item.getSuperficie(),
            item.getDiagnostico(),
            item.getProcedimientoSugerido(),
            item.getPrecio(),
            item.getPrioridad() != null ? item.getPrioridad() : "MEDIA",
            item.getOrigen() != null ? item.getOrigen() : (item.getNumeroPieza() != null ? "ODONTOGRAMA" : "MANUAL"),
            item.getEstado(),
            citaId,
            item.getObservaciones(),
            item.getFechaRealizacion()
        );
    }
}
