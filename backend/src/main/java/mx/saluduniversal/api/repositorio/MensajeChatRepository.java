package mx.saluduniversal.api.repositorio;

import java.util.List;
import mx.saluduniversal.api.dominio.AutorMensaje;
import mx.saluduniversal.api.dominio.MensajeChat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeChatRepository extends JpaRepository<MensajeChat, Long> {
    List<MensajeChat> findByEvaluacionIdOrderByIdAsc(Long evaluacionId);
    long countByEvaluacionIdAndAutor(Long evaluacionId, AutorMensaje autor);
}
