package mx.saluduniversal.api.ia;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import mx.saluduniversal.api.config.AppProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Cliente mínimo de la API de mensajes de Anthropic (Claude). */
@Component
public class ClienteClaude {

    public record Mensaje(String role, String content) {}

    private final AppProperties.Ia cfg;
    private final RestClient http;

    public ClienteClaude(AppProperties props) {
        this.cfg = props.ia();
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(45));
        this.http = RestClient.builder()
                .baseUrl(cfg == null || cfg.url() == null ? "https://api.anthropic.com" : cfg.url())
                .requestFactory(fabrica)
                .build();
    }

    public boolean disponible() {
        return cfg != null && cfg.habilitada();
    }

    @SuppressWarnings("unchecked")
    public String completar(String sistema, List<Mensaje> mensajes, int maxTokens) {
        Map<String, Object> cuerpo = Map.of(
                "model", cfg.modelo(),
                "max_tokens", maxTokens,
                "system", sistema,
                "messages", mensajes);
        Map<String, Object> resp = http.post()
                .uri("/v1/messages")
                .header("x-api-key", cfg.apiKey())
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo)
                .retrieve()
                .body(Map.class);
        if (resp == null || !(resp.get("content") instanceof List<?> bloques)) {
            throw new IllegalStateException("Respuesta vacía de la IA");
        }
        StringBuilder texto = new StringBuilder();
        for (Object b : bloques) {
            if (b instanceof Map<?, ?> m && "text".equals(m.get("type"))) texto.append(m.get("text"));
        }
        if (texto.isEmpty()) throw new IllegalStateException("La IA no devolvió texto");
        return texto.toString().trim();
    }
}
