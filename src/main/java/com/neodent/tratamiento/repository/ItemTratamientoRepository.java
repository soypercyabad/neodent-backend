package com.neodent.tratamiento.repository;

import com.neodent.tratamiento.model.ItemTratamiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ItemTratamientoRepository extends JpaRepository<ItemTratamiento, Long> {

    List<ItemTratamiento> findByPlanTratamientoId(Long planId);

    List<ItemTratamiento> findByCitaId(Long citaId);

    List<ItemTratamiento> findByPlanTratamientoPacienteIdAndEstado(Long pacienteId, String estado);
}

