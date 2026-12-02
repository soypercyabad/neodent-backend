package com.neodent.tratamiento.repository;

import com.neodent.tratamiento.model.PlanTratamiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlanTratamientoRepository extends JpaRepository<PlanTratamiento, Long> {

    List<PlanTratamiento> findByPacienteIdOrderByFechaCreacionDesc(Long pacienteId);

    Optional<PlanTratamiento> findFirstByPacienteIdOrderByFechaCreacionDesc(Long pacienteId);

    Optional<PlanTratamiento> findByOdontogramaId(Long odontogramaId);
}

