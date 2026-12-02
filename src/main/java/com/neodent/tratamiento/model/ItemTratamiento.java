package com.neodent.tratamiento.model;

import com.neodent.cita.model.Cita;
import com.neodent.servicio.model.Servicio;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "item_tratamiento")
@Getter
@Setter
@NoArgsConstructor
public class ItemTratamiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_item_tratamiento")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_plan_tratamiento", nullable = false)
    private PlanTratamiento planTratamiento;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_servicio")
    private Servicio servicio;

    @Column(name = "numero_pieza")
    private Integer numeroPieza;

    @Column(name = "superficie", length = 50)
    private String superficie;

    @Column(name = "diagnostico", length = 150)
    private String diagnostico;

    @Column(name = "procedimiento_sugerido", nullable = false, length = 150)
    private String procedimientoSugerido;

    @Column(name = "precio", nullable = false, precision = 10, scale = 2)
    private BigDecimal precio = BigDecimal.ZERO;

    @Column(name = "prioridad", nullable = false, length = 20)
    private String prioridad = "MEDIA"; // ALTA, MEDIA, BAJA

    @Column(name = "origen", nullable = false, length = 30)
    private String origen = "ODONTOGRAMA"; // ODONTOGRAMA, MANUAL

    @Column(name = "estado", nullable = false, length = 30)
    private String estado = "PRESUPUESTADO"; // PRESUPUESTADO (o PENDIENTE), REALIZADO, CANCELADO

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cita")
    private Cita cita;

    @Column(name = "observaciones", length = 255)
    private String observaciones;

    @Column(name = "fecha_realizacion")
    private LocalDateTime fechaRealizacion;

    public ItemTratamiento(PlanTratamiento planTratamiento, Servicio servicio, Integer numeroPieza,
                           String superficie, String diagnostico, String procedimientoSugerido,
                           BigDecimal precio, String observaciones) {
        this.planTratamiento = planTratamiento;
        this.servicio = servicio;
        this.numeroPieza = numeroPieza;
        this.superficie = superficie;
        this.diagnostico = diagnostico;
        this.procedimientoSugerido = procedimientoSugerido;
        this.precio = precio != null ? precio : BigDecimal.ZERO;
        this.observaciones = observaciones;
        this.estado = "PENDIENTE";
    }
}

