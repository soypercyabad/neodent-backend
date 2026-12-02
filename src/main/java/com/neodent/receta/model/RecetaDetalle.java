package com.neodent.receta.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "receta_detalle")
@Getter
@Setter
@NoArgsConstructor
public class RecetaDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_receta_detalle")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_receta", nullable = false)
    private Receta receta;

    @Column(name = "medicamento", nullable = false, length = 150)
    private String medicamento;

    @Column(name = "concentracion", length = 80)
    private String concentracion;

    @Column(name = "forma_farmaceutica", length = 60)
    private String formaFarmaceutica;

    @Column(name = "dosis", length = 100)
    private String dosis;

    @Column(name = "via_administracion", length = 80)
    private String viaAdministracion;

    @Column(name = "tipo_administracion", length = 30)
    private String tipoAdministracion;

    @Column(name = "frecuencia", length = 100)
    private String frecuencia;

    @Column(name = "duracion", length = 100)
    private String duracion;

    @Column(name = "condicion_administracion", length = 150)
    private String condicionAdministracion;

    @Column(name = "dosis_maxima_24h", length = 80)
    private String dosisMaxima24h;

    @Column(name = "observaciones", length = 255)
    private String observaciones;
}

