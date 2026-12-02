package com.neodent.pago.repository;

import com.neodent.pago.model.Pago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PagoRepository extends JpaRepository<Pago, Long> {

    List<Pago> findByCitaIdOrderByFechaPagoDesc(Long citaId);

    List<Pago> findByPacienteIdOrderByFechaPagoDesc(Long pacienteId);

    boolean existsByCitaIdAndEstadoPago(Long citaId, String estadoPago);

    Optional<Pago> findFirstByCitaIdAndEstadoPago(Long citaId, String estadoPago);
}

