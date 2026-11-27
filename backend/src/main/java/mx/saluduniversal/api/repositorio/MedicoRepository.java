package mx.saluduniversal.api.repositorio;

import java.util.List;
import java.util.Optional;
import mx.saluduniversal.api.dominio.Medico;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MedicoRepository extends JpaRepository<Medico, Long> {
    Optional<Medico> findByUsuario_Id(Long usuarioId);
    boolean existsByCedulaProfesionalIgnoreCase(String cedula);

    @Query("select m from Medico m join fetch m.usuario order by m.nombre")
    List<Medico> listarConUsuario();
}
