package mx.saluduniversal.api.repositorio;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import mx.saluduniversal.api.dominio.Cita;
import mx.saluduniversal.api.dominio.EstadoCita;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CitaRepository extends JpaRepository<Cita, Long> {

    @Query("""
        select c from Cita c join fetch c.paciente join fetch c.medico
        where c.medico.id = :medicoId and c.fechaHora >= :desde and c.fechaHora < :hasta
        order by c.fechaHora""")
    List<Cita> delMedicoEntre(@Param("medicoId") Long medicoId, @Param("desde") Instant desde, @Param("hasta") Instant hasta);

    @Query("select c from Cita c join fetch c.medico where c.paciente.id = :pacienteId order by c.fechaHora desc")
    List<Cita> delPaciente(@Param("pacienteId") Long pacienteId);

    @Query("select distinct c.paciente.id from Cita c where c.medico.id = :medicoId")
    List<Long> pacientesDelMedico(@Param("medicoId") Long medicoId);

    boolean existsByPaciente_IdAndMedico_Id(Long pacienteId, Long medicoId);

    boolean existsByMedico_IdAndFechaHoraAndEstadoNotIn(Long medicoId, Instant fechaHora, Collection<EstadoCita> estados);
}
