package com.neodent.pago.model;

import com.neodent.cita.model.Cita;
import com.neodent.paciente.model.Paciente;
import com.neodent.usuario.model.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pago")
@Getter
@Setter
@NoArgsConstructor
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cita", nullable = false)
    private Cita cita;

    @Column(name = "id_estado_pago", nullable = false)
    private Integer idEstadoPago = 2; // 2 = PAGADO

    @Column(name = "id_medio_pago", nullable = false)
    private Integer idMedioPago = 2; // 1 = YAPE_QR, 2 = EFECTIVO

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_paciente", nullable = false)
    private Paciente paciente;

    @Column(name = "monto", nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Column(name = "metodo_pago", nullable = false, length = 50)
    private String metodoPago;

    @Column(name = "estado_pago", nullable = false, length = 30)
    private String estadoPago = "PAGADO";

    @Column(name = "tipo_comprobante", nullable = false, length = 30)
    private String tipoComprobante = "BOLETA";

    @Column(name = "numero_comprobante", length = 50)
    private String numeroComprobante;

    @Column(name = "numero_operacion", length = 100)
    private String numeroOperacion;

    @Column(name = "codigo_operacion", length = 100)
    private String codigoOperacion;

    @Column(name = "concepto", length = 255)
    private String concepto;

    @Column(name = "observacion", length = 255)
    private String observacion;

    @Column(name = "es_adicional", nullable = false)
    private Boolean esAdicional = false;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_registro", nullable = false)
    private Usuario registradoPor;

    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago = LocalDateTime.now();

    @Column(name = "fecha_creacion", insertable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    public Pago(Cita cita, Paciente paciente, BigDecimal monto, String metodoPago,
                String tipoComprobante, String numeroOperacion, String concepto,
                Boolean esAdicional, Usuario registradoPor) {
        this.cita = cita;
        this.paciente = paciente;
        this.monto = monto;
        this.metodoPago = metodoPago;
        this.tipoComprobante = tipoComprobante;
        this.numeroOperacion = numeroOperacion;
        this.codigoOperacion = numeroOperacion;
        this.concepto = concepto;
        this.observacion = concepto;
        this.esAdicional = esAdicional != null ? esAdicional : false;
        this.usuario = registradoPor;
        this.registradoPor = registradoPor;
        this.fechaPago = LocalDateTime.now();
        this.estadoPago = "PAGADO";
        this.idEstadoPago = 2; // PAGADO
        this.idMedioPago = "YAPE".equalsIgnoreCase(metodoPago) ? 1 : 2;
    }
}
