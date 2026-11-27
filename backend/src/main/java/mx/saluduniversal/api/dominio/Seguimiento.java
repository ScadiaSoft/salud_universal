package mx.saluduniversal.api.dominio;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "seguimiento")
public class Seguimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medico_id", nullable = false)
    private Medico medico;

    @Column(name = "evaluacion_id")
    private Long evaluacionId;

    @Column(nullable = false, columnDefinition = "text")
    private String nota;

    @Column(columnDefinition = "text")
    private String indicaciones;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_paciente", length = 15)
    private EstadoPaciente estadoPaciente;

    @Column(name = "proxima_revision")
    private LocalDate proximaRevision;

    @Column(name = "creado_en", columnDefinition = "timestamptz", nullable = false, updatable = false)
    private Instant creadoEn;

    @PrePersist
    void alCrear() {
        if (creadoEn == null) creadoEn = Instant.now();
    }

    public Long getId() { return id; }

    public Paciente getPaciente() { return paciente; }
    public void setPaciente(Paciente paciente) { this.paciente = paciente; }

    public Medico getMedico() { return medico; }
    public void setMedico(Medico medico) { this.medico = medico; }

    public Long getEvaluacionId() { return evaluacionId; }
    public void setEvaluacionId(Long evaluacionId) { this.evaluacionId = evaluacionId; }

    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }

    public String getIndicaciones() { return indicaciones; }
    public void setIndicaciones(String indicaciones) { this.indicaciones = indicaciones; }

    public EstadoPaciente getEstadoPaciente() { return estadoPaciente; }
    public void setEstadoPaciente(EstadoPaciente estadoPaciente) { this.estadoPaciente = estadoPaciente; }

    public LocalDate getProximaRevision() { return proximaRevision; }
    public void setProximaRevision(LocalDate proximaRevision) { this.proximaRevision = proximaRevision; }

    public Instant getCreadoEn() { return creadoEn; }
    public void setCreadoEn(Instant creadoEn) { this.creadoEn = creadoEn; }
}
