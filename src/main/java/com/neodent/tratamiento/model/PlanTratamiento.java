package com.neodent.tratamiento.model;

import com.neodent.odontograma.model.Odontograma;
import com.neodent.odontologo.model.Odontologo;
import com.neodent.paciente.model.Paciente;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "plan_tratamiento")
@Getter
@Setter
@NoArgsConstructor
public class PlanTratamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plan_tratamiento")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_paciente", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_odontograma")
    private Odontograma odontograma;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_odontologo")
    private Odontologo odontologo;

    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre = "Plan de Tratamiento Odontológico";

    @Column(name = "estado", nullable = false, length = 30)
    private String estado = "PROPUESTO"; // PROPUESTO, ACEPTADO, EN_PROCESO, FINALIZADO, CANCELADO

    @Column(name = "costo_total", precision = 10, scale = 2)
    private BigDecimal costoTotal = BigDecimal.ZERO;

    @Column(name = "observaciones", columnDefinition = "TEXT")
    private String observaciones;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @Column(name = "fecha_aceptacion")
    private LocalDateTime fechaAceptacion;

    @OneToMany(mappedBy = "planTratamiento", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItemTratamiento> items = new ArrayList<>();

    public PlanTratamiento(Paciente paciente, Odontograma odontograma, Odontologo odontologo, String nombre, String observaciones) {
        this.paciente = paciente;
        this.odontograma = odontograma;
        this.odontologo = odontologo;
        this.nombre = nombre != null && !nombre.isBlank() ? nombre : "Plan de Tratamiento Odontológico";
        this.observaciones = observaciones;
        this.estado = "PROPUESTO";
        this.fechaCreacion = LocalDateTime.now();
        this.costoTotal = BigDecimal.ZERO;
    }

    public void recalcularTotal() {
        if (this.items == null || this.items.isEmpty()) {
            this.costoTotal = BigDecimal.ZERO;
            return;
        }
        this.costoTotal = this.items.stream()
            .map(ItemTratamiento::getPrecio)
            .filter(p -> p != null)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

