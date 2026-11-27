package mx.saluduniversal.api.servicio;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import mx.saluduniversal.api.config.AppProperties;
import mx.saluduniversal.api.dominio.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final int horas;

    public TokenService(JwtEncoder encoder, AppProperties props) {
        this.encoder = encoder;
        this.horas = props.jwtHoras() > 0 ? props.jwtHoras() : 8;
    }

    public String generar(Usuario u) {
        Instant ahora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("salud-universal")
                .issuedAt(ahora)
                .expiresAt(ahora.plus(horas, ChronoUnit.HOURS))
                .subject(u.getId().toString())
                .claim("rol", u.getRol().name())
                .claim("nombre", u.getNombre() == null ? "" : u.getNombre())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
