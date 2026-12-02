package com.neodent.cita.service;

import com.neodent.auth.service.AccountInvitation;
import com.neodent.auth.service.AccountInvitationService;
import com.neodent.cita.dto.request.CancelarCitaRequest;
import com.neodent.cita.dto.request.FinalizarAtencionRequest;
import com.neodent.cita.dto.request.MarcarNoAsistioRequest;
import com.neodent.cita.dto.request.ReprogramarCitaRequest;
import com.neodent.cita.dto.response.CitaResponse;
import com.neodent.cita.dto.response.CitaResumenResponse;
import com.neodent.cita.dto.response.DetalleCitaResponse;
import com.neodent.cita.dto.response.HistorialCitaResponse;
import com.neodent.cita.model.Cita;
import com.neodent.cita.model.EstadoCita;
import com.neodent.cita.model.HistorialCita;
import com.neodent.cita.model.ReservaCitaTemporal;
import com.neodent.cita.repository.BloqueoHorarioRepository;
import com.neodent.cita.repository.CitaRepository;
import com.neodent.cita.repository.EstadoCitaRepository;
import com.neodent.cita.repository.HistorialCitaRepository;
import com.neodent.cita.repository.HorarioOdontologoRepository;
import com.neodent.cita.repository.ReservaCitaTemporalRepository;
import com.neodent.historia.model.EvolucionClinica;
import com.neodent.historia.model.HistoriaClinica;
import com.neodent.historia.repository.EvolucionClinicaRepository;
import com.neodent.historia.repository.HistoriaClinicaRepository;
import com.neodent.notification.dto.CitaConfirmadaEmailData;
import com.neodent.notification.dto.CitaCanceladaEmailData;
import com.neodent.notification.dto.CitaReprogramadaEmailData;
import com.neodent.notification.service.EmailService;
import com.neodent.odontograma.repository.OdontogramaRepository;
import com.neodent.tratamiento.model.ItemTratamiento;
import com.neodent.tratamiento.repository.ItemTratamientoRepository;
import com.neodent.odontologo.model.Odontologo;
import com.neodent.odontologo.repository.OdontologoRepository;
import com.neodent.paciente.model.Paciente;
import com.neodent.servicio.repository.ServicioSedeRepository;
import com.neodent.shared.constants.AppConstants;
import com.neodent.shared.exception.ConflictException;
import com.neodent.shared.exception.ForbiddenException;
import com.neodent.shared.exception.ResourceNotFoundException;
import com.neodent.shared.response.PaginaResponse;
import com.neodent.usuario.model.Usuario;
import com.neodent.notification.model.TipoNotificacion;
import com.neodent.notification.service.NotificacionService;
import com.neodent.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CitaService {

    private final ReservaCitaTemporalRepository reservaRepository;
    private final CitaRepository citaRepository;
    private final EstadoCitaRepository estadoCitaRepository;
    private final BloqueoHorarioRepository bloqueoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AccountInvitationService accountInvitationService;
    private final HistorialCitaRepository historialCitaRepository;
    private final HorarioOdontologoRepository horarioRepository;
    private final OdontologoRepository odontologoRepository;
    private final EmailService emailService;
    private final NotificacionService notificacionService;
    private final ServicioSedeRepository servicioSedeRepository;
    private final HistoriaClinicaRepository historiaRepository;
    private final EvolucionClinicaRepository evolucionRepository;
    private final OdontogramaRepository odontogramaRepository;
    private final ItemTratamientoRepository itemTratamientoRepository;
    private final Clock clock;
    private static final long TOLERANCIA_NO_ASISTENCIA_MINUTOS = 15;
    private static final long TOLERANCIA_INICIO_ATENCION_MINUTOS = 15;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Transactional
    public CitaResponse confirmarCita(String tokenReserva, Long usuarioId, List<String> roles) {
        LocalDateTime ahora = LocalDateTime.now(clock);

        ReservaCitaTemporal reserva = reservaRepository.findPorTokenParaConfirmar(tokenReserva)
            .orElseThrow(() -> new ResourceNotFoundException("Reserva temporal no encontrada o ya utilizada"));

        if (roles != null && roles.contains(AppConstants.Roles.PACIENTE)) {
            Paciente pacienteReserva = reserva.getPaciente();

            if (pacienteReserva.getUsuario() == null || !pacienteReserva.getUsuario().getId().equals(usuarioId)) {
                throw new ForbiddenException("La reserva no pertenece al paciente autenticado");
            }
        }

        if (!reserva.getFechaExpiracion().isAfter(ahora)) {
            throw new ConflictException("La reserva temporal ha expirado");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        Long odontologoId = reserva.getOdontologoEspecialidad().getOdontologo().getId();

        odontologoRepository.bloquearParaReserva(odontologoId)
            .orElseThrow(() -> new ResourceNotFoundException("Odontólogo no encontrado"));

        ahora = LocalDateTime.now(clock);
        if (!reserva.getFechaExpiracion().isAfter(ahora)) {
            throw new ConflictException("La reserva temporal ha expirado");
        }

        if (reserva.getServicioSolicitado() != null) {
            Integer servicioId = reserva.getServicioSolicitado().getId();
            Integer sedeId = reserva.getSede().getId();

            if (!Boolean.TRUE.equals(reserva.getServicioSolicitado().getActivo())
                || !Boolean.TRUE.equals(reserva.getSede().getActivo())
                || !servicioSedeRepository.existsByIdServicioAndIdSedeAndActivoTrue(servicioId, sedeId)) {

                throw new ConflictException(
                    "El servicio ya no está disponible en la sede seleccionada. Selecciona otro horario"
                );
            }
        }

        boolean bloqueado = bloqueoRepository.contarBloqueos(
            odontologoId,
            reserva.getSede().getId(),
            reserva.getFechaHoraInicio(),
            reserva.getFechaHoraFin()
        ) > 0;

        if (bloqueado) {
            throw new ConflictException("El odontólogo ya no está disponible en ese horario");
        }

        boolean existeCita = citaRepository.existeCitaActivaEnHorario(
            odontologoId,
            reserva.getFechaHoraInicio(),
            reserva.getFechaHoraFin()
        );

        if (existeCita) {
            throw new ConflictException("El horario ya se encuentra ocupado");
        }

        EstadoCita estadoProgramada = estadoCitaRepository
            .findByNombreAndActivoTrue(AppConstants.EstadosCita.PROGRAMADA)
            .orElseThrow(() -> new ResourceNotFoundException("Estado PROGRAMADA no configurado"));

        Cita cita = new Cita();
        cita.setPaciente(reserva.getPaciente());
        cita.setOdontologoEspecialidad(reserva.getOdontologoEspecialidad());
        cita.setSede(reserva.getSede());
        cita.setServicioSolicitado(reserva.getServicioSolicitado());
        cita.setEstado(estadoProgramada);
        cita.setFechaHoraInicio(reserva.getFechaHoraInicio());
        cita.setFechaHoraFin(reserva.getFechaHoraFin());
        cita.setCreadoPor(usuario);

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historialCreacion = new HistorialCita();
        historialCreacion.setCita(citaGuardada);
        historialCreacion.setUsuario(usuario);
        historialCreacion.setAccion(AppConstants.AccionesHistorialCita.CREADA);
        historialCreacion.setEstadoAnterior(null);
        historialCreacion.setEstadoNuevo(estadoProgramada);
        historialCreacion.setFechaHoraAnterior(null);
        historialCreacion.setFechaHoraNueva(citaGuardada.getFechaHoraInicio());
        historialCreacion.setMotivo("Cita programada");

        historialCitaRepository.save(historialCreacion);

        reserva.setConfirmada(true);
        reservaRepository.save(reserva);

        try {
            enviarCorreoCita(citaGuardada);
        } catch (Exception ex) {
            log.error(
                "La cita {} fue registrada, pero no se pudo enviar el correo: {}",
                citaGuardada.getId(),
                ex.getMessage(),
                ex
            );
        }

        Integer servicioId = citaGuardada.getServicioSolicitado() != null
            ? citaGuardada.getServicioSolicitado().getId()
            : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Cita registrada correctamente"
        );
    }

    private void enviarCorreoCita(Cita cita) {
        Paciente paciente = cita.getPaciente();

        if (paciente.getCorreo() == null || paciente.getCorreo().isBlank()) {
            log.warn("No se envió correo para la cita {} porque el paciente {} no tiene email", cita.getId(), paciente.getId());
            return;
        }

        String ctaTexto;
        String ctaUrl;

        if (paciente.getUsuario() == null) {
            AccountInvitation invitacion = accountInvitationService.generar(paciente);
            ctaTexto = "CREAR MI CUENTA";
            ctaUrl = invitacion.activationUrl();
        } else {
            ctaTexto = "VER MI PROGRAMACIÓN";
            ctaUrl = frontendUrl + "/login?redirect=/mis-citas/" + cita.getId();
        }

        var odontologoEspecialidad = cita.getOdontologoEspecialidad();
        var personalOdontologo = odontologoEspecialidad.getOdontologo().getPersonal();

        String nombrePaciente = construirNombre(paciente.getNombres(), paciente.getApellidoPaterno(), paciente.getApellidoMaterno());
        String nombreOdontologo = construirNombre(personalOdontologo.getNombres(), personalOdontologo.getApellidoPaterno(), personalOdontologo.getApellidoMaterno());
        
        DateTimeFormatter fecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter hora = DateTimeFormatter.ofPattern("hh:mm a");

        CitaConfirmadaEmailData data = new CitaConfirmadaEmailData(
            nombrePaciente,
            cita.getFechaHoraInicio().format(fecha),
            cita.getFechaHoraInicio().format(hora),
            nombreOdontologo,
            odontologoEspecialidad.getEspecialidad().getNombre(),
            cita.getSede().getNombre(),
            ctaTexto,
            ctaUrl
        );

        emailService.enviarCitaConfirmada(paciente.getCorreo(), data);
    }

    private String construirNombre(String nombres, String apellidoPaterno, String apellidoMaterno) {
        StringBuilder nombre = new StringBuilder();

        if (nombres != null && !nombres.isBlank()) {
            nombre.append(nombres);
        }
        if (apellidoPaterno != null && !apellidoPaterno.isBlank()) {
            nombre.append(" ").append(apellidoPaterno);
        }
        if (apellidoMaterno != null && !apellidoMaterno.isBlank()) {
            nombre.append(" ").append(apellidoMaterno);
        }

        return nombre.toString().trim();
    }

    @Transactional
    public CitaResponse reprogramarCita(Long citaId, ReprogramarCitaRequest request, Long usuarioId) {
        LocalDateTime ahora = LocalDateTime.now(clock);

        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        String estadoActual = cita.getEstado().getNombre();

        if (!cita.getFechaHoraInicio().isAfter(ahora)) {
            throw new ConflictException("Una cita cuya hora ya pasó no puede reprogramarse. Registra la inasistencia y crea una nueva cita.");
        }

        if (!AppConstants.EstadosCita.PROGRAMADA.equals(estadoActual)
            && !AppConstants.EstadosCita.CONFIRMADA.equals(estadoActual)) {
            throw new ConflictException("La cita no puede ser reprogramada en su estado actual");
        }

        if (cita.getServicioSolicitado() != null) {
            Integer servicioId = cita.getServicioSolicitado().getId();
            Integer sedeId = cita.getSede().getId();

            if (!Boolean.TRUE.equals(cita.getServicioSolicitado().getActivo())
                || !Boolean.TRUE.equals(cita.getSede().getActivo())
                || !servicioSedeRepository.existsByIdServicioAndIdSedeAndActivoTrue(servicioId, sedeId)) {

                throw new ConflictException(
                    "El servicio ya no está disponible en esta sede para reprogramar la cita"
                );
            }
        }

        LocalDateTime nuevoInicio = request.fechaHoraInicio();

        if (nuevoInicio.equals(cita.getFechaHoraInicio())) {
            throw new ConflictException("La nueva fecha y hora debe ser diferente a la actual");
        }

        if (!nuevoInicio.isAfter(ahora)) {
            throw new ConflictException("La nueva fecha y hora debe ser futura");
        }

        long duracion = Duration
            .between(cita.getFechaHoraInicio(), cita.getFechaHoraFin())
            .toMinutes();

        if (duracion <= 0) {
            throw new ConflictException("La duración de la cita no es válida");
        }

        LocalDateTime nuevoFin = nuevoInicio.plusMinutes(duracion);
        byte diaSemana = (byte) nuevoInicio.getDayOfWeek().getValue();

        boolean dentroHorario = horarioRepository.existeHorarioDisponible(
            cita.getOdontologoEspecialidad().getId(),
            cita.getSede().getId(),
            diaSemana,
            nuevoInicio.toLocalDate(),
            nuevoInicio.toLocalTime(),
            nuevoFin.toLocalTime()
        );

        if (!dentroHorario) {
            throw new ConflictException(
                "El horario seleccionado está fuera del horario de atención del odontólogo"
            );
        }

        Long odontologoId = cita.getOdontologoEspecialidad().getOdontologo().getId();

        odontologoRepository.bloquearParaReserva(odontologoId)
            .orElseThrow(() -> new ResourceNotFoundException("Odontólogo no encontrado"));

        ahora = LocalDateTime.now(clock);
        if (!nuevoInicio.isAfter(ahora)) {
            throw new ConflictException("La nueva fecha y hora debe ser futura");
        }

        boolean bloqueado = bloqueoRepository.contarBloqueos(
            odontologoId,
            cita.getSede().getId(),
            nuevoInicio,
            nuevoFin
        ) > 0;

        if (bloqueado) {
            throw new ConflictException("El odontólogo no está disponible en ese horario");
        }

        boolean existeCita = citaRepository.existeOtraCitaActivaEnHorario(
            citaId,
            odontologoId,
            nuevoInicio,
            nuevoFin
        );

        if (existeCita) {
            throw new ConflictException("El horario ya se encuentra ocupado");
        }

        boolean existeHold = reservaRepository.existeReservaVigente(
            odontologoId,
            nuevoInicio,
            nuevoFin,
            ahora
        );

        if (existeHold) {
            throw new ConflictException("El horario está siendo reservado por otro usuario");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoProgramada = estadoCitaRepository
            .findByNombreAndActivoTrue(AppConstants.EstadosCita.PROGRAMADA)
            .orElseThrow(() -> new ResourceNotFoundException("Estado PROGRAMADA no configurado"));

        LocalDateTime fechaAnterior = cita.getFechaHoraInicio();
        EstadoCita estadoAnterior = cita.getEstado();

        cita.setFechaHoraInicio(nuevoInicio);
        cita.setFechaHoraFin(nuevoFin);
        cita.setEstado(estadoProgramada);
        cita.setConfirmadaEn(null);

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.REPROGRAMADA);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoProgramada);
        historial.setFechaHoraAnterior(fechaAnterior);
        historial.setFechaHoraNueva(nuevoInicio);
        historial.setMotivo(request.motivo());

        historialCitaRepository.save(historial);

        try {
            enviarCorreoReprogramacion(
                citaGuardada,
                fechaAnterior,
                request.motivo()
            );
        } catch (Exception ex) {
            log.error(
                "La cita {} fue reprogramada, pero no se pudo enviar el correo: {}",
                citaGuardada.getId(),
                ex.getMessage(),
                ex
            );
        }

        Integer servicioId = citaGuardada.getServicioSolicitado() != null
            ? citaGuardada.getServicioSolicitado().getId()
            : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Cita reprogramada correctamente"
        );
    }

    @Transactional
    public CitaResponse cancelarCita(Long citaId, CancelarCitaRequest request, Long usuarioId) {
        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        String estadoActual = cita.getEstado().getNombre();
        LocalDateTime ahora = LocalDateTime.now(clock);

        if (!cita.getFechaHoraInicio().isAfter(ahora)) {
            throw new ConflictException("Esta cita ya no puede cancelarse porque su hora programada ya pasó.");
        }

        boolean cancelable =
            AppConstants.EstadosCita.PROGRAMADA.equals(estadoActual)
            || AppConstants.EstadosCita.CONFIRMADA.equals(estadoActual);

        if (!cancelable) {
            throw new ConflictException("La cita no puede ser cancelada en su estado actual");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoCancelada = estadoCitaRepository
            .findByNombreAndActivoTrue(AppConstants.EstadosCita.CANCELADA)
            .orElseThrow(() -> new ResourceNotFoundException("Estado CANCELADA no configurado"));

        EstadoCita estadoAnterior = cita.getEstado();
        LocalDateTime fechaHoraAnterior = cita.getFechaHoraInicio();

        cita.setEstado(estadoCancelada);
        cita.setConfirmadaEn(null);
        if (request.motivo() != null && !request.motivo().isBlank()) {
            cita.setMotivo(request.motivo().trim());
        }

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.CANCELADA);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoCancelada);
        historial.setFechaHoraAnterior(fechaHoraAnterior);
        historial.setFechaHoraNueva(null);
        historial.setMotivo(request.motivo());

        historialCitaRepository.save(historial);

        try {
            enviarCorreoCancelacion(citaGuardada, fechaHoraAnterior, request.motivo());
        } catch (Exception ex) {
            log.error("La cita {} fue cancelada, pero no se pudo enviar el correo: {}",
                citaGuardada.getId(), ex.getMessage(), ex);
        }

        try {
            if (citaGuardada.getPaciente() != null && citaGuardada.getPaciente().getUsuario() != null) {
                DateTimeFormatter fechaFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                DateTimeFormatter horaFmt = DateTimeFormatter.ofPattern("hh:mm a");
                String fechaStr = fechaHoraAnterior.format(fechaFmt);
                String horaStr = fechaHoraAnterior.format(horaFmt);
                String motivoStr = (request.motivo() != null && !request.motivo().isBlank())
                    ? request.motivo()
                    : "No especificado";

                String mensaje = String.format("Tu cita del %s a las %s fue cancelada. Motivo: %s",
                    fechaStr, horaStr, motivoStr);

                notificacionService.crearNotificacion(
                    citaGuardada.getPaciente().getUsuario().getId(),
                    TipoNotificacion.CANCELACION_CITA,
                    "Cita cancelada",
                    mensaje,
                    "/mis-citas/" + citaGuardada.getId(),
                    "CITA",
                    citaGuardada.getId()
                );
            }
        } catch (Exception ex) {
            log.error("La cita {} fue cancelada, pero no se pudo crear la notificación en portal: {}",
                citaGuardada.getId(), ex.getMessage(), ex);
        }

        Integer servicioId = citaGuardada.getServicioSolicitado() != null
            ? citaGuardada.getServicioSolicitado().getId()
            : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Cita cancelada correctamente"
        );
    }

    @Transactional
    public CitaResponse marcarNoAsistio(Long citaId, MarcarNoAsistioRequest request, Long usuarioId) {
        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        String estadoActual = cita.getEstado().getNombre();

        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDateTime limiteAsistencia = cita.getFechaHoraInicio().plusMinutes(TOLERANCIA_NO_ASISTENCIA_MINUTOS);

        if (ahora.isBefore(limiteAsistencia)) {
            throw new ConflictException("La cita todavía no puede marcarse como NO_ASISTIO");
        }

        boolean permitido = AppConstants.EstadosCita.PROGRAMADA.equals(estadoActual)
            || AppConstants.EstadosCita.CONFIRMADA.equals(estadoActual);

        if (!permitido) {
            throw new ConflictException("La cita no puede marcarse como NO_ASISTIO en su estado actual");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoNoAsistio = estadoCitaRepository.findByNombreAndActivoTrue(AppConstants.EstadosCita.NO_ASISTIO)
            .orElseThrow(() -> new ResourceNotFoundException("Estado NO_ASISTIO no configurado"));

        EstadoCita estadoAnterior = cita.getEstado();
        LocalDateTime fechaHoraAnterior = cita.getFechaHoraInicio();

        cita.setEstado(estadoNoAsistio);
        cita.setConfirmadaEn(null);
        if (request.motivo() != null && !request.motivo().isBlank()) {
            cita.setMotivo(request.motivo().trim());
        }

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.NO_ASISTIO);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoNoAsistio);
        historial.setFechaHoraAnterior(fechaHoraAnterior);
        historial.setFechaHoraNueva(null);
        historial.setMotivo(request.motivo());

        historialCitaRepository.save(historial);

        Integer servicioId = citaGuardada.getServicioSolicitado() != null ? citaGuardada.getServicioSolicitado().getId() : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Cita marcada como NO_ASISTIO correctamente"
        );
    }

    @Transactional
    public CitaResponse confirmarAsistencia(Long citaId, Long usuarioId) {
        LocalDateTime ahora = LocalDateTime.now(clock);

        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        String estadoActual = cita.getEstado().getNombre();

        if (!AppConstants.EstadosCita.PROGRAMADA.equals(estadoActual)) {
            throw new ConflictException("La cita no puede confirmarse en su estado actual");
        }

        if (!cita.getFechaHoraInicio().isAfter(ahora)) {
            throw new ConflictException("Esta cita no puede confirmarse porque su hora programada ya pasó.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoConfirmada = estadoCitaRepository.findByNombreAndActivoTrue(AppConstants.EstadosCita.CONFIRMADA)
            .orElseThrow(() -> new ResourceNotFoundException("Estado CONFIRMADA no configurado"));

        EstadoCita estadoAnterior = cita.getEstado();

        cita.setEstado(estadoConfirmada);
        cita.setConfirmadaEn(ahora);

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.CONFIRMADA);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoConfirmada);
        historial.setFechaHoraAnterior(null);
        historial.setFechaHoraNueva(null);
        historial.setMotivo("Asistencia confirmada");

        historialCitaRepository.save(historial);

        Integer servicioId = citaGuardada.getServicioSolicitado() != null ? citaGuardada.getServicioSolicitado().getId() : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Asistencia confirmada correctamente"
        );
    }

    @Transactional
    public CitaResponse iniciarAtencion(Long citaId, Long usuarioId) {
        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        validarOdontologoPropietario(cita, usuarioId);

        String estadoActual = cita.getEstado().getNombre();
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDateTime inicioPermitido = cita.getFechaHoraInicio().minusMinutes(TOLERANCIA_INICIO_ATENCION_MINUTOS);

        if (ahora.isBefore(inicioPermitido)) {
            throw new ConflictException("La atención solo puede iniciarse hasta 15 minutos antes de la hora programada");
        }

        if (!AppConstants.EstadosCita.CONFIRMADA.equals(estadoActual)) {
            throw new ConflictException("La cita no puede iniciar atención en su estado actual");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoEnAtencion = estadoCitaRepository.findByNombreAndActivoTrue(AppConstants.EstadosCita.EN_ATENCION)
            .orElseThrow(() -> new ResourceNotFoundException("Estado EN_ATENCION no configurado"));

        EstadoCita estadoAnterior = cita.getEstado();

        cita.setEstado(estadoEnAtencion);

        Cita citaGuardada = citaRepository.save(cita);

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.EN_ATENCION);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoEnAtencion);
        historial.setMotivo("Inicio de atención");

        historialCitaRepository.save(historial);

        Integer servicioId = citaGuardada.getServicioSolicitado() != null ? citaGuardada.getServicioSolicitado().getId() : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Atención iniciada correctamente"
        );
    }

    @Transactional
    public CitaResponse finalizarAtencion(Long citaId, FinalizarAtencionRequest request, Long usuarioId) {
        Cita cita = citaRepository.findByIdParaActualizar(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        validarOdontologoPropietario(cita, usuarioId);

        String estadoActual = cita.getEstado().getNombre();

        if (!AppConstants.EstadosCita.EN_ATENCION.equals(estadoActual)) {
            throw new ConflictException("La cita no puede finalizar atención en su estado actual");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));

        EstadoCita estadoAtendida = estadoCitaRepository.findByNombreAndActivoTrue(AppConstants.EstadosCita.ATENDIDA)
            .orElseThrow(() -> new ResourceNotFoundException("Estado ATENDIDA no configurado"));

        EstadoCita estadoAnterior = cita.getEstado();

        cita.setEstado(estadoAtendida);

        Cita citaGuardada = citaRepository.save(cita);

        // Si se envió registro clínico de atención, persistirlo atómicamente vinculado a la cita
        if (request != null && request.diagnostico() != null && !request.diagnostico().isBlank()) {
            Long pacienteId = citaGuardada.getPaciente().getId();
            HistoriaClinica historia = historiaRepository.findByPacienteId(pacienteId)
                .orElseGet(() -> {
                    HistoriaClinica nuevaHc = new HistoriaClinica(citaGuardada.getPaciente(), null, null, null);
                    return historiaRepository.save(nuevaHc);
                });

            Odontologo odontologo = citaGuardada.getOdontologoEspecialidad().getOdontologo();

            EvolucionClinica evolucion = evolucionRepository.findByCitaId(citaGuardada.getId())
                .orElseGet(() -> new EvolucionClinica(
                    historia,
                    citaGuardada,
                    odontologo,
                    request.diagnostico().trim(),
                    request.procedimiento() != null ? request.procedimiento().trim() : null,
                    request.indicaciones() != null ? request.indicaciones().trim() : null,
                    request.observaciones() != null ? request.observaciones().trim() : null
                ));

            if (evolucion.getId() != null) {
                evolucion.setDiagnostico(request.diagnostico().trim());
                if (request.procedimiento() != null) evolucion.setProcedimiento(request.procedimiento().trim());
                if (request.indicaciones() != null) evolucion.setIndicaciones(request.indicaciones().trim());
                if (request.observaciones() != null) evolucion.setObservaciones(request.observaciones().trim());
            }

            evolucionRepository.save(evolucion);
            log.info("Evolución clínica registrada atómicamente para cita ID: {} y paciente ID: {}", citaGuardada.getId(), pacienteId);

            if (Boolean.TRUE.equals(request.actualizarOdontograma())) {
                odontogramaRepository.findFirstByHistoriaClinicaIdOrderByFechaDesc(historia.getId())
                    .ifPresent(od -> {
                        od.setCita(citaGuardada);
                        if (request.observacionesOdontograma() != null && !request.observacionesOdontograma().isBlank()) {
                            od.setObservaciones(request.observacionesOdontograma().trim());
                        }
                        odontogramaRepository.save(od);
                        log.info("Odontograma ID: {} vinculado a cita ID: {}", od.getId(), citaGuardada.getId());
                    });
            }
        }

        // Marcar ítems de plan de tratamiento asociados a esta cita como REALIZADOS
        List<ItemTratamiento> itemsTratamiento = itemTratamientoRepository.findByCitaId(citaGuardada.getId());
        LocalDateTime fechaFinAtencion = LocalDateTime.now(clock);
        for (ItemTratamiento it : itemsTratamiento) {
            it.setEstado("REALIZADO");
            it.setFechaRealizacion(fechaFinAtencion);
            itemTratamientoRepository.save(it);
            log.info("Ítem de tratamiento ID: {} marcado como REALIZADO tras finalizar cita ID: {}", it.getId(), citaGuardada.getId());
        }

        HistorialCita historial = new HistorialCita();
        historial.setCita(citaGuardada);
        historial.setUsuario(usuario);
        historial.setAccion(AppConstants.AccionesHistorialCita.ATENDIDA);
        historial.setEstadoAnterior(estadoAnterior);
        historial.setEstadoNuevo(estadoAtendida);
        historial.setMotivo(request != null && request.procedimiento() != null && !request.procedimiento().isBlank() 
            ? "Atención finalizada: " + request.procedimiento().trim() 
            : "Atención finalizada");

        historialCitaRepository.save(historial);

        Integer servicioId = citaGuardada.getServicioSolicitado() != null ? citaGuardada.getServicioSolicitado().getId() : null;

        return new CitaResponse(
            citaGuardada.getId(),
            citaGuardada.getPaciente().getId(),
            citaGuardada.getOdontologoEspecialidad().getId(),
            citaGuardada.getSede().getId(),
            servicioId,
            citaGuardada.getEstado().getNombre(),
            citaGuardada.getFechaHoraInicio(),
            citaGuardada.getFechaHoraFin(),
            "Atención finalizada correctamente"
        );
    }

    @Transactional
    public CitaResponse finalizarAtencion(Long citaId, Long usuarioId) {
        return finalizarAtencion(citaId, null, usuarioId);
    }

    private void validarOdontologoPropietario(Cita cita, Long usuarioId) {
        Usuario usuarioOdontologo = cita.getOdontologoEspecialidad().getOdontologo().getPersonal().getUsuario();

        if (usuarioOdontologo == null || !usuarioOdontologo.getId().equals(usuarioId)) {
            throw new ForbiddenException("No tienes permisos para gestionar esta cita");
        }
    }

    @Transactional(readOnly = true)
    public Page<CitaResponse> obtenerMisCitas(Long usuarioId, Pageable pageable) {
        Page<Cita> citas = citaRepository.findByPacienteUsuarioIdOrderByFechaHoraInicioDesc(usuarioId, pageable);

        return citas.map(cita -> {
            Integer servicioId = cita.getServicioSolicitado() != null ? cita.getServicioSolicitado().getId() : null;

            return new CitaResponse(
                cita.getId(),
                cita.getPaciente().getId(),
                cita.getOdontologoEspecialidad().getId(),
                cita.getSede().getId(),
                servicioId,
                cita.getEstado().getNombre(),
                cita.getFechaHoraInicio(),
                cita.getFechaHoraFin(),
                "Cita consultada correctamente"
            );
        });
    }

    @Transactional(readOnly = true)
    public Page<CitaResponse> obtenerMiAgenda(Long usuarioId, Pageable pageable) {
        Page<Cita> citas = citaRepository.findByOdontologoEspecialidadOdontologoPersonalUsuarioIdOrderByFechaHoraInicioDesc(usuarioId, pageable);

        return citas.map(cita -> {
            Integer servicioId = cita.getServicioSolicitado() != null ? cita.getServicioSolicitado().getId() : null;

            return new CitaResponse(
                cita.getId(),
                cita.getPaciente().getId(),
                cita.getOdontologoEspecialidad().getId(),
                cita.getSede().getId(),
                servicioId,
                cita.getEstado().getNombre(),
                cita.getFechaHoraInicio(),
                cita.getFechaHoraFin(),
                "Cita consultada correctamente"
            );
        });
    }

    @Transactional(readOnly = true)
    public List<CitaResponse> obtenerAgenda(LocalDate fecha, Long odontologoId, String estado, Integer sedeId) {
        LocalDateTime inicioDia = fecha != null ? fecha.atStartOfDay() : null;
        LocalDateTime finDia = fecha != null ? fecha.plusDays(1).atStartOfDay() : null;

        String estadoNormalizado = estado != null && !estado.isBlank()
            ? estado.trim().toUpperCase()
            : null;

        List<Cita> citas = citaRepository.buscarAgenda(
            odontologoId,
            estadoNormalizado,
            sedeId,
            inicioDia,
            finDia
        );

        return citas.stream()
            .map(cita -> {
                Integer servicioId = cita.getServicioSolicitado() != null ? cita.getServicioSolicitado().getId() : null;

                return new CitaResponse(
                    cita.getId(),
                    cita.getPaciente().getId(),
                    cita.getOdontologoEspecialidad().getId(),
                    cita.getSede().getId(),
                    servicioId,
                    cita.getEstado().getNombre(),
                    cita.getFechaHoraInicio(),
                    cita.getFechaHoraFin(),
                    "Cita consultada correctamente"
                );
            })
            .toList();
    }
    
    private void enviarCorreoReprogramacion(Cita cita, LocalDateTime fechaAnterior, String motivo) {
        Paciente paciente = cita.getPaciente();

        if (paciente.getCorreo() == null || paciente.getCorreo().isBlank()) {
            return;
        }

        var odontologoEspecialidad = cita.getOdontologoEspecialidad();
        var personal = odontologoEspecialidad.getOdontologo().getPersonal();

        DateTimeFormatter fecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter hora = DateTimeFormatter.ofPattern("hh:mm a");

        CitaReprogramadaEmailData data = new CitaReprogramadaEmailData(
            construirNombre(paciente.getNombres(), paciente.getApellidoPaterno(), paciente.getApellidoMaterno()),
            fechaAnterior.format(fecha),
            fechaAnterior.format(hora),
            cita.getFechaHoraInicio().format(fecha),
            cita.getFechaHoraInicio().format(hora),
            construirNombre(personal.getNombres(), personal.getApellidoPaterno(), personal.getApellidoMaterno()),
            odontologoEspecialidad.getEspecialidad().getNombre(),
            cita.getSede().getNombre(),
            motivo,
            frontendUrl + "/login?redirect=/mis-citas/" + cita.getId()
        );

        emailService.enviarCitaReprogramada(paciente.getCorreo(), data);
    }

    private void enviarCorreoCancelacion(Cita cita, LocalDateTime fechaAnterior, String motivo) {
        Paciente paciente = cita.getPaciente();

        if (paciente.getCorreo() == null || paciente.getCorreo().isBlank()) {
            return;
        }

        var odontologoEspecialidad = cita.getOdontologoEspecialidad();
        var personal = odontologoEspecialidad.getOdontologo().getPersonal();

        DateTimeFormatter fecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        DateTimeFormatter hora = DateTimeFormatter.ofPattern("hh:mm a");

        String ctaUrl = frontendUrl + "/login?redirect=/mis-citas/" + cita.getId();

        CitaCanceladaEmailData data = new CitaCanceladaEmailData(
            construirNombre(paciente.getNombres(), paciente.getApellidoPaterno(), paciente.getApellidoMaterno()),
            fechaAnterior.format(fecha),
            fechaAnterior.format(hora),
            construirNombre(personal.getNombres(), personal.getApellidoPaterno(), personal.getApellidoMaterno()),
            odontologoEspecialidad.getEspecialidad().getNombre(),
            cita.getSede().getNombre(),
            motivo,
            ctaUrl
        );

        emailService.enviarCitaCancelada(paciente.getCorreo(), data);
    }

    @Transactional(readOnly = true)
    public DetalleCitaResponse obtenerDetalle(Long citaId, Long usuarioId, List<String> roles) {
        Cita cita = citaRepository.findById(citaId)
            .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada"));

        boolean administrativo = roles != null && (
            roles.contains(AppConstants.Roles.ADMIN) ||
            roles.contains(AppConstants.Roles.RECEPCIONISTA)
        );

        boolean pacientePropio = roles != null && roles.contains(AppConstants.Roles.PACIENTE)
            && cita.getPaciente().getUsuario() != null
            && cita.getPaciente().getUsuario().getId().equals(usuarioId);

        boolean odontologoPropio = roles != null && roles.contains(AppConstants.Roles.ODONTOLOGO)
            && cita.getOdontologoEspecialidad().getOdontologo().getPersonal().getUsuario().getId().equals(usuarioId);

        if (!administrativo && !pacientePropio && !odontologoPropio) {
            throw new ResourceNotFoundException("Cita no encontrada");
        }

        return mapearDetalle(cita);
    }

    @Transactional(readOnly = true)
    public List<DetalleCitaResponse> obtenerAgendaDetallada(LocalDate fecha) {
        LocalDateTime inicio = fecha != null ? fecha.atStartOfDay() : null;
        LocalDateTime fin = fecha != null ? fecha.plusDays(1).atStartOfDay() : null;

        return citaRepository.buscarAgenda(null, null, null, inicio, fin)
            .stream().map(this::mapearDetalle).toList();
    }

    @Transactional(readOnly = true)
    public PaginaResponse<CitaResumenResponse> obtenerAgendaDetalladaPaginada(
        LocalDate fecha,
        String estado,
        String vista,
        Long odontologoId,
        Long odontologoUsuarioId,
        Integer sedeId,
        String buscar,
        Pageable pageable
    ) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDate hoy = ahora.toLocalDate();
        LocalDate manana = hoy.plusDays(1);

        LocalDateTime inicio = null;
        LocalDateTime fin = null;
        List<String> estadosExcluidos = null;
        List<String> estadosIncluidos = null;
        String estadoFiltro = estado;

        if (fecha != null) {
            inicio = fecha.atStartOfDay();
            fin = fecha.plusDays(1).atStartOfDay();
        }

        if (vista != null && !vista.isBlank()) {
            switch (vista.toUpperCase().trim()) {
                case "HOY" -> {
                    inicio = hoy.atStartOfDay();
                    fin = manana.atStartOfDay();
                }
                case "MANANA_CONFIRMAR" -> {
                    inicio = manana.atStartOfDay();
                    fin = manana.plusDays(1).atStartOfDay();
                    estadoFiltro = "PROGRAMADA";
                }
                case "PROXIMAS" -> {
                    inicio = ahora;
                    estadosExcluidos = List.of("ATENDIDA", "CANCELADA", "NO_ASISTIO");
                }
                case "HISTORIAL" -> {
                    estadosIncluidos = List.of("ATENDIDA", "CANCELADA", "NO_ASISTIO");
                }
                default -> {}
            }
        }

        Page<Cita> pagina = citaRepository.buscarAgendaPaginada(
            odontologoId,
            odontologoUsuarioId,
            estadoFiltro,
            sedeId,
            inicio,
            fin,
            estadosExcluidos,
            estadosIncluidos,
            buscar,
            pageable
        );

        return PaginaResponse.de(pagina.map(this::mapearResumen));
    }

    private CitaResumenResponse mapearResumen(Cita cita) {
        var paciente = cita.getPaciente();
        var odontologo = cita.getOdontologoEspecialidad().getOdontologo();
        var personal = odontologo.getPersonal();
        var servicio = cita.getServicioSolicitado();
        var sede = cita.getSede();

        return new CitaResumenResponse(
            cita.getId(),
            paciente.getId(),
            nombreCompleto(
                paciente.getNombres(),
                paciente.getApellidoPaterno(),
                paciente.getApellidoMaterno()
            ),
            paciente.getTelefono(),
            paciente.getTipoDocumento() != null ? paciente.getTipoDocumento().getCodigo() : null,
            paciente.getNumeroDocumento(),
            nombreCompleto(
                personal.getNombres(),
                personal.getApellidoPaterno(),
                personal.getApellidoMaterno()
            ),
            cita.getOdontologoEspecialidad().getEspecialidad().getNombre(),
            sede != null ? sede.getNombre() : null,
            servicio != null ? servicio.getNombre() : "Servicio no especificado",
            cita.getFechaHoraInicio(),
            cita.getFechaHoraFin(),
            servicio != null && servicio.getDuracionMinutos() != null ? servicio.getDuracionMinutos().intValue() : null,
            cita.getEstado() != null ? cita.getEstado().getNombre() : null
        );
    }

    private DetalleCitaResponse mapearDetalle(Cita cita) {
        var paciente = cita.getPaciente();
        var odontologo = cita.getOdontologoEspecialidad().getOdontologo();
        var personal = odontologo.getPersonal();
        var servicio = cita.getServicioSolicitado();
        var sede = cita.getSede();
        var creador = cita.getCreadoPor();

        String creadoPor = creador.getAliasInterno() != null ? creador.getAliasInterno() : creador.getCorreo();

        return new DetalleCitaResponse(
            cita.getId(),

            paciente.getId(),
            nombreCompleto(
                paciente.getNombres(),
                paciente.getApellidoPaterno(),
                paciente.getApellidoMaterno()
            ),
            paciente.getTipoDocumento().getCodigo(),
            paciente.getNumeroDocumento(),
            paciente.getTelefono(),
            paciente.getCorreo(),

            cita.getOdontologoEspecialidad().getId(),
            odontologo.getId(),
            nombreCompleto(
                personal.getNombres(),
                personal.getApellidoPaterno(),
                personal.getApellidoMaterno()
            ),
            cita.getOdontologoEspecialidad().getEspecialidad().getNombre(),

            sede.getId(),
            sede.getNombre(),
            sede.getDireccion(),

            servicio != null ? servicio.getId() : null,
            servicio != null ? servicio.getNombre() : "Servicio no especificado",
            servicio != null ? servicio.getDescripcion() : null,
            servicio != null ? servicio.getDuracionMinutos().intValue() : null,
            servicio != null ? servicio.getPrecioReferencial() : null,

            cita.getEstado().getNombre(),
            cita.getFechaHoraInicio(),
            cita.getFechaHoraFin(),

            obtenerMotivoEfectivo(cita),
            cita.getObservaciones(),
            cita.getConfirmadaEn(),

            creadoPor,
            cita.getFechaCreacion(),
            cita.getFechaActualizacion()
        );
    }

    private String obtenerMotivoEfectivo(Cita cita) {
        if (cita.getMotivo() != null && !cita.getMotivo().isBlank()) {
            return cita.getMotivo();
        }

        if (cita.getId() != null) {
            var historiales = historialCitaRepository.findByCitaIdOrderByFechaCreacionDesc(cita.getId());
            for (var h : historiales) {
                if (h.getMotivo() != null && !h.getMotivo().isBlank()) {
                    return h.getMotivo();
                }
            }
        }

        return null;
    }

    private String nombreCompleto(String nombres, String apellidoPaterno, String apellidoMaterno) {
        return (nombres + " " + apellidoPaterno + " " +
            (apellidoMaterno != null ? apellidoMaterno : "")).trim();
    }

    @Transactional(readOnly = true)
    public List<HistorialCitaResponse> obtenerHistorial(Long citaId) {
        if (!citaRepository.existsById(citaId)) {
            throw new ResourceNotFoundException("Cita no encontrada");
        }

        return historialCitaRepository
            .findByCitaIdOrderByFechaCreacionDesc(citaId)
            .stream()
            .map(h -> new HistorialCitaResponse(
                h.getId(),
                h.getAccion(),
                h.getEstadoAnterior() != null ? h.getEstadoAnterior().getNombre() : null,
                h.getEstadoNuevo() != null ? h.getEstadoNuevo().getNombre() : null,
                h.getFechaHoraAnterior(),
                h.getFechaHoraNueva(),
                h.getMotivo(),
                h.getUsuario().getAliasInterno() != null ? h.getUsuario().getAliasInterno() : h.getUsuario().getCorreo(),
                h.getFechaCreacion()
            ))
            .toList();
    }
}