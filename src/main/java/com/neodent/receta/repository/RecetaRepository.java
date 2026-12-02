package com.neodent.receta.repository;

import com.neodent.receta.model.Receta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecetaRepository extends JpaRepository<Receta, Long> {

    @EntityGraph(attributePaths = {"detalles", "odontologo", "odontologo.personal"})
    List<Receta> findByPacienteIdOrderByFechaDesc(Long pacienteId);

    @EntityGraph(attributePaths = {"detalles", "odontologo", "odontologo.personal"})
    List<Receta> findByCitaIdOrderByFechaDesc(Long citaId);
}

