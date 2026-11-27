package mx.saluduniversal.api.dominio;

import jakarta.persistence.*;
import java.time.Instant;
import org.hibernate.annotations.ColumnTransformer;

@Entity
@Table(name = "evaluacion")
public class Evaluacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoEvaluacion estado = EstadoEvaluacion.EN_CHAT;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Urgencia urgencia;

    /** JSON con el {@link mx.saluduniversal.api.ia.ResultadoIa}; se guarda como texto y PostgreSQL lo convierte a jsonb. */
    @ColumnTransformer(write = "?::jsonb")
    @Column(name = "resultado_ia", columnDefinition = "jsonb")
    private String resultadoIa;

    @Column(name = "alarma_activada", nullable = false)
    private boolean alarmaActivada;

    @Column(length = 250)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "medico_id")
    private Medico medico;

    @Column(name = "creado_en", columnDefinition = "timestamptz", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "finalizado_en", columnDefinition = "timestamptz")
    private Instant finalizadoEn;

    @PrePersist
    void alCrear() {
        if (creadoEn == null) creadoEn = Instant.now();
    }

    public Long getId() { return id; }

    public Paciente getPaciente() { return paciente; }
    public void setPaciente(Paciente paciente) { this.paciente = paciente; }

    public EstadoEvaluacion getEstado() { return estado; }
    public void setEstado(EstadoEvaluacion estado) { this.estado = estado; }

    public Urgencia getUrgencia() { return urgencia; }
    public void setUrgencia(Urgencia urgencia) { this.urgencia = urgencia; }

    public String getResultadoIa() { return resultadoIa; }
    public void setResultadoIa(String resultadoIa) { this.resultadoIa = resultadoIa; }

    public boolean isAlarmaActivada() { return alarmaActivada; }
    public void setAlarmaActivada(boolean alarmaActivada) { this.alarmaActivada = alarmaActivada; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public Medico getMedico() { return medico; }
    public void setMedico(Medico medico) { this.medico = medico; }

    public Instant getCreadoEn() { return creadoEn; }
    public void setCreadoEn(Instant creadoEn) { this.creadoEn = creadoEn; }

    public Instant getFinalizadoEn() { return finalizadoEn; }
    public void setFinalizadoEn(Instant finalizadoEn) { this.finalizadoEn = finalizadoEn; }
}
