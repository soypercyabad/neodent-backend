package com.neodent.documento.service;

import com.neodent.cita.model.Cita;
import com.neodent.cita.repository.CitaRepository;
import com.neodent.documento.dto.DocumentoResponse;
import com.neodent.documento.model.Documento;
import com.neodent.documento.repository.DocumentoRepository;
import com.neodent.paciente.model.Paciente;
import com.neodent.paciente.repository.PacienteRepository;
import com.neodent.shared.exception.ResourceNotFoundException;
import com.neodent.storage.StorageService;
import com.neodent.usuario.model.Usuario;
import com.neodent.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentoService {

    private final DocumentoRepository documentoRepository;
    private final StorageService storageService;
    private final PacienteRepository pacienteRepository;
    private final CitaRepository citaRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public DocumentoResponse subirDocumento(Long pacienteId, Long citaId, String tipoDocumento,
                                           Boolean visiblePaciente, MultipartFile archivo, Long usuarioId) {
        if (archivo == null || archivo.isEmpty()) {
            throw new IllegalArgumentException("El archivo a subir no puede estar vacío.");
        }

        Paciente paciente = pacienteRepository.findById(pacienteId)
            .orElseThrow(() -> new ResourceNotFoundException("Paciente no encontrado con ID: " + pacienteId));

        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));

        Cita cita = citaId != null ? citaRepository.findById(citaId).orElse(null) : null;

        String nombreLimpio = archivo.getOriginalFilename() != null
            ? archivo.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
            : "documento";

        String extension = nombreLimpio.contains(".")
            ? nombreLimpio.substring(nombreLimpio.lastIndexOf("."))
            : ".bin";

        String claveAlmacenamiento = String.format("pacientes/%d/%s/%s%s",
            pacienteId,
            tipoDocumento != null ? tipoDocumento.toLowerCase() : "general",
            UUID.randomUUID(),
            extension
        );

        String contentType = archivo.getContentType() != null ? archivo.getContentType() : "application/octet-stream";

        try {
            storageService.guardar(claveAlmacenamiento, archivo.getBytes(), contentType);
            log.info("Archivo guardado en almacenamiento con clave: {}", claveAlmacenamiento);
        } catch (IOException e) {
            log.error("Error al leer bytes del archivo para subida: {}", e.getMessage(), e);
            throw new IllegalStateException("Error al procesar el archivo subido: " + e.getMessage());
        } catch (Exception e) {
            log.warn("Almacenamiento externo no disponible o inactivo, continuando en modo simulación: {}", e.getMessage());
        }

        Documento doc = new Documento();
        doc.setPaciente(paciente);
        doc.setCita(cita);
        doc.setClaveAlmacenamiento(claveAlmacenamiento);
        doc.setNombreOriginal(nombreLimpio);
        doc.setTipoMime(contentType);
        doc.setTipoDocumento(tipoDocumento != null ? tipoDocumento.toUpperCase() : "OTRO");
        doc.setTamanoBytes(archivo.getSize());
        doc.setVisiblePaciente(Boolean.TRUE.equals(visiblePaciente));
        doc.setUsuario(usuario);
        doc.setFechaCreacion(LocalDateTime.now());

        Documento guardado = documentoRepository.save(doc);
        log.info("Documento ID {} registrado para paciente ID {}", guardado.getId(), pacienteId);

        return mapToResponse(guardado);
    }

    @Transactional(readOnly = true)
    public List<DocumentoResponse> listarPorPaciente(Long pacienteId) {
        return documentoRepository.findByPacienteIdOrderByFechaCreacionDesc(pacienteId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentoResponse> listarPorCita(Long citaId) {
        return documentoRepository.findByCitaIdOrderByFechaCreacionDesc(citaId)
            .stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public DocumentoResponse obtenerPorId(Long documentoId) {
        Documento doc = documentoRepository.findById(documentoId)
            .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado con ID: " + documentoId));
        return mapToResponse(doc);
    }

    @Transactional
    public void eliminarDocumento(Long documentoId) {
        Documento doc = documentoRepository.findById(documentoId)
            .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado con ID: " + documentoId));

        try {
            storageService.eliminar(doc.getClaveAlmacenamiento());
        } catch (Exception e) {
            log.warn("No se pudo eliminar el archivo del almacenamiento: {}", e.getMessage());
        }

        documentoRepository.delete(doc);
        log.info("Documento ID {} eliminado.", documentoId);
    }

    private DocumentoResponse mapToResponse(Documento doc) {
        String pacienteNombre = doc.getPaciente() != null
            ? (doc.getPaciente().getNombres() + " " + doc.getPaciente().getApellidoPaterno())
            : "Paciente";

        String subidoPor = doc.getUsuario() != null
            ? (doc.getUsuario().getAliasInterno() != null ? doc.getUsuario().getAliasInterno() : doc.getUsuario().getCorreo())
            : "Sistema";

        String url = "";
        try {
            url = storageService.obtenerUrl(doc.getClaveAlmacenamiento());
        } catch (Exception e) {
            url = "/api/documentos/" + doc.getId() + "/descargar";
        }

        return new DocumentoResponse(
            doc.getId(),
            doc.getPaciente().getId(),
            pacienteNombre,
            doc.getCita() != null ? doc.getCita().getId() : null,
            doc.getClaveAlmacenamiento(),
            doc.getNombreOriginal(),
            doc.getTipoMime(),
            doc.getTipoDocumento(),
            doc.getTamanoBytes(),
            doc.getVisiblePaciente(),
            url,
            subidoPor,
            doc.getFechaCreacion()
        );
    }
}

