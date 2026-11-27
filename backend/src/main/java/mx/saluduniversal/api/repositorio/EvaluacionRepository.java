package mx.saluduniversal.api.repositorio;

import java.util.List;
import java.util.Optional;
import mx.saluduniversal.api.dominio.EstadoEvaluacion;
import mx.saluduniversal.api.dominio.Evaluacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvaluacionRepository extends JpaRepository<Evaluacion, Long> {

    @Query("select e from Evaluacion e left join fetch e.medico where e.paciente.id = :pacienteId order by e.creadoEn desc")
    List<Evaluacion> delPaciente(@Param("pacienteId") Long pacienteId);

    Optional<Evaluacion> findFirstByPaciente_IdAndEstadoOrderByCreadoEnDesc(Long pacienteId, EstadoEvaluacion estado);

    @Query("select e from Evaluacion e join fetch e.paciente left join fetch e.medico where e.estado = :estado order by e.creadoEn")
    List<Evaluacion> porEstado(@Param("estado") EstadoEvaluacion estado);

    @Query("select e from Evaluacion e join fetch e.paciente where e.medico.id = :medicoId order by e.creadoEn desc")
    List<Evaluacion> revisadasPor(@Param("medicoId") Long medicoId);

    @Query("select distinct e.paciente.id from Evaluacion e where e.medico.id = :medicoId")
    List<Long> pacientesDelMedico(@Param("medicoId") Long medicoId);

    boolean existsByPaciente_IdAndMedico_Id(Long pacienteId, Long medicoId);
    boolean existsByPaciente_IdAndEstado(Long pacienteId, EstadoEvaluacion estado);
    long countByEstado(EstadoEvaluacion estado);
    long countByPaciente_Id(Long pacienteId);
    long countByPaciente_IdAndEstado(Long pacienteId, EstadoEvaluacion estado);
}
