package mx.saluduniversal.api.web;

import org.springframework.security.oauth2.jwt.Jwt;

final class Sesion {

    private Sesion() {}

    /** El "sub" del JWT es el id del usuario. */
    static Long usuarioId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
