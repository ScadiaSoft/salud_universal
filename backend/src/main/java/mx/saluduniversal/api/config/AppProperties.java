package mx.saluduniversal.api.config;

import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración propia de la aplicación (prefijo {@code app} en application.yml). */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String jwtSecret,
        int jwtHoras,
        String zonaHoraria,
        boolean seedDemo,
        List<String> corsOrigenes,
        Ia ia) {

    public record Ia(String apiKey, String modelo, String url) {
        public boolean habilitada() {
            return apiKey != null && !apiKey.isBlank();
        }
    }

    public ZoneId zona() {
        return ZoneId.of(zonaHoraria == null ? "America/Mexico_City" : zonaHoraria);
    }
}
