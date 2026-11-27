package mx.saluduniversal.api.dominio;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "revision_medica")
public class RevisionMedica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluacion_id", nullable = false)
    private Long evaluacionId;

    /** Referencia a usuario.id del médico (según el esquema V1). */
    @Column(name = "medico_id", nullable = false)
    private Long medicoUsuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private DecisionRevision decision;

    @Column(nullable = false, columnDefinition = "text")
    private String nota;

    @Column(name = "creado_en", columnDefinition = "timestamptz", nullable = false, updatable = false)
    private Instant creadoEn;

    @PrePersist
    void alCrear() {
        if (creadoEn == null) creadoEn = Instant.now();
    }

    public Long getId() { return id; }

    public Long getEvaluacionId() { return evaluacionId; }
    public void setEvaluacionId(Long evaluacionId) { this.evaluacionId = evaluacionId; }

    public Long getMedicoUsuarioId() { return medicoUsuarioId; }
    public void setMedicoUsuarioId(Long medicoUsuarioId) { this.medicoUsuarioId = medicoUsuarioId; }

    public DecisionRevision getDecision() { return decision; }
    public void setDecision(DecisionRevision decision) { this.decision = decision; }

    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }

    public Instant getCreadoEn() { return creadoEn; }
    public void setCreadoEn(Instant creadoEn) { this.creadoEn = creadoEn; }
}
