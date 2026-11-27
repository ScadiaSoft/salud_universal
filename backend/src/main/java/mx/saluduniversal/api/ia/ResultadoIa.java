package mx.saluduniversal.api.ia;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;

/**
 * Pre-evaluación generada por el asistente. Es material de apoyo para el médico:
 * no es un diagnóstico. {@code posiblesCausas} solo se muestra al médico.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ResultadoIa(
        String urgencia,
        String resumen,
        List<String> sintomas,
        List<String> posiblesCausas,
        List<String> recomendaciones,
        List<String> signosAlarma,
        String especialidadSugerida,
        String motor,
        Instant generadoEn) {

    public ResultadoIa conMotor(String motor) {
        return new ResultadoIa(urgencia, resumen, sintomas, posiblesCausas, recomendaciones, signosAlarma,
                especialidadSugerida, motor, Instant.now());
    }

    public ResultadoIa conUrgencia(String nueva) {
        return new ResultadoIa(nueva, resumen, sintomas, posiblesCausas, recomendaciones, signosAlarma,
                especialidadSugerida, motor, generadoEn);
    }
}
