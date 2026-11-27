package mx.saluduniversal.api.repositorio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mx.saluduniversal.api.dominio.Paciente;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PacienteRepository extends JpaRepository<Paciente, Long> {
    Optional<Paciente> findByUsuario_Id(Long usuarioId);
    List<Paciente> findByIdInOrderByNombreAsc(Collection<Long> ids);
}
