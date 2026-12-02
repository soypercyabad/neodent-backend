package com.neodent.receta.service;

import com.neodent.cita.model.Cita;
import com.neodent.cita.repository.CitaRepository;
import com.neodent.odontologo.model.Odontologo;
import com.neodent.odontologo.repository.OdontologoRepository;
import com.neodent.paciente.model.Paciente;
import com.neodent.paciente.repository.PacienteRepository;
import com.neodent.personal.model.Personal;
import com.neodent.receta.dto.RecetaDto;
import com.neodent.receta.model.Receta;
import com.neodent.receta.model.RecetaDetalle;
import com.neodent.receta.repository.RecetaRepository;
import com.neodent.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecetaService {

    private final RecetaRepository recetaRepository;
    private final PacienteRepository pacienteRepository;
    private final CitaRepository citaRepository;
    private final OdontologoRepository odontologoRepository;

    @Transactional
    public RecetaDto.Response crearReceta(Long pacienteId, RecetaDto.CrearRequest request, Long usuarioId) {
        Paciente paciente = pacienteRepository.findById(pacienteId)
            .orElseThrow(() -> new ResourceNotFoundException("Paciente no encontrado con ID: " + pacienteId));

        Cita cita = request.citaId() != null
            ? citaRepository.findById(request.citaId()).orElse(null)
            : null;

        Odontologo odontologo = odontologoRepository.findByPersonalUsuarioId(usuarioId)
            .orElseGet(() -> {
                if (cita != null && cita.getOdontologoEspecialidad() != null) {
                    return cita.getOdontologoEspecialidad().getOdontologo();
                }
                return odontologoRepository.findAll().stream()
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró un odontólogo asociado para emitir la receta."));
            });

        Receta receta = new Receta();
        receta.setPaciente(paciente);
        receta.setOdontologo(odontologo);
        receta.setCita(cita);
        receta.setFecha(LocalDateTime.now());
        receta.setIndicacionesGenerales(limpiar(request.indicacionesGenerales()));

        for (RecetaDto.ItemRequest item : request.detalles()) {
            RecetaDetalle det = new RecetaDetalle();
            det.setMedicamento(item.medicamento().trim());
            det.setConcentracion(limpiar(item.concentracion()));
            det.setFormaFarmaceutica(limpiar(item.formaFarmaceutica()));
            det.setDosis(limpiar(item.dosis()));
            det.setViaAdministracion(limpiar(item.viaAdministracion()));
            det.setTipoAdministracion(limpiar(item.tipoAdministracion()));
            det.setFrecuencia(limpiar(item.frecuencia()));
            det.setDuracion(limpiar(item.duracion()));
            det.setCondicionAdministracion(limpiar(item.condicionAdministracion()));
            det.setDosisMaxima24h(limpiar(item.dosisMaxima24h()));
            det.setObservaciones(limpiar(item.observaciones()));
            receta.agregarDetalle(det);
        }

        Receta guardada = recetaRepository.save(receta);
        log.info("Receta ID {} emitida para paciente ID {} con {} medicamento(s)",
            guardada.getId(), pacienteId, guardada.getDetalles().size());

        return mapToResponse(guardada);
    }

    @Transactional(readOnly = true)
    public List<RecetaDto.Response> listarPorPaciente(Long pacienteId) {
        return recetaRepository.findByPacienteIdOrderByFechaDesc(pacienteId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<RecetaDto.Response> listarPorCita(Long citaId) {
        return recetaRepository.findByCitaIdOrderByFechaDesc(citaId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    private String limpiar(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }

    private RecetaDto.Response mapToResponse(Receta r) {
        String odNombre = "Odontólogo";
        String colegiatura = "-";
        if (r.getOdontologo() != null) {
            colegiatura = r.getOdontologo().getNumeroColegiatura() != null
                ? r.getOdontologo().getNumeroColegiatura()
                : "-";
            if (r.getOdontologo().getPersonal() != null) {
                Personal p = r.getOdontologo().getPersonal();
                odNombre = String.format("Dr(a). %s %s", p.getNombres(), p.getApellidoPaterno());
            }
        }

        List<RecetaDto.ItemResponse> items = r.getDetalles().stream()
            .map(d -> new RecetaDto.ItemResponse(
                d.getId(),
                d.getMedicamento(),
                d.getConcentracion(),
                d.getFormaFarmaceutica(),
                d.getDosis(),
                d.getViaAdministracion(),
                d.getTipoAdministracion(),
                d.getFrecuencia(),
                d.getDuracion(),
                d.getCondicionAdministracion(),
                d.getDosisMaxima24h(),
                d.getObservaciones()
            ))
            .toList();

        String codigo = String.format("RX-%06d", r.getId());

        return new RecetaDto.Response(
            r.getId(),
            codigo,
            r.getPaciente().getId(),
            r.getOdontologo() != null ? r.getOdontologo().getId() : null,
            odNombre,
            colegiatura,
            r.getCita() != null ? r.getCita().getId() : null,
            r.getFecha(),
            r.getIndicacionesGenerales(),
            items
        );
    }
}

