package mx.saluduniversal.api.repositorio;

import java.time.Instant;
import java.util.List;
import mx.saluduniversal.api.dominio.Auditoria;
import mx.saluduniversal.api.dominio.Rol;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {

    @Query("""
        select a from Auditoria a, Usuario u
        where u.id = a.usuarioId and u.rol = :rol and a.creadoEn >= :desde and a.creadoEn < :hasta
        order by a.creadoEn desc""")
    List<Auditoria> porRol(@Param("rol") Rol rol, @Param("desde") Instant desde, @Param("hasta") Instant hasta, Pageable pagina);

    @Query("""
        select a from Auditoria a
        where a.usuarioId = :usuarioId and a.creadoEn >= :desde and a.creadoEn < :hasta
        order by a.creadoEn desc""")
    List<Auditoria> porUsuario(@Param("usuarioId") Long usuarioId, @Param("desde") Instant desde, @Param("hasta") Instant hasta, Pageable pagina);

    long countByCreadoEnGreaterThanEqual(Instant desde);
}
