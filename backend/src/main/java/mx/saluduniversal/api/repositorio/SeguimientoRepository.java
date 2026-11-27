package mx.saluduniversal.api.repositorio;

import java.util.List;
import mx.saluduniversal.api.dominio.Seguimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeguimientoRepository extends JpaRepository<Seguimiento, Long> {

    @Query("select s from Seguimiento s join fetch s.medico where s.paciente.id = :pacienteId order by s.creadoEn desc")
    List<Seguimiento> delPaciente(@Param("pacienteId") Long pacienteId);

    @Query("select distinct s.paciente.id from Seguimiento s where s.medico.id = :medicoId")
    List<Long> pacientesDelMedico(@Param("medicoId") Long medicoId);

    boolean existsByPaciente_IdAndMedico_Id(Long pacienteId, Long medicoId);
}
