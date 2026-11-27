package mx.saluduniversal.api.repositorio;

import java.util.List;
import mx.saluduniversal.api.dominio.RevisionMedica;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevisionMedicaRepository extends JpaRepository<RevisionMedica, Long> {
    List<RevisionMedica> findByEvaluacionIdOrderByCreadoEnDesc(Long evaluacionId);
}
