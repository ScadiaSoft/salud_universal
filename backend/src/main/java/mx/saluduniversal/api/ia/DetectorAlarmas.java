package mx.saluduniversal.api.ia;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Detección determinista de signos de alarma en lo que escribe el paciente.
 * Se ejecuta SIEMPRE antes del modelo de IA: una emergencia nunca depende de la respuesta del modelo.
 */
@Component
public class DetectorAlarmas {

    public enum Tipo { EMERGENCIA_MEDICA, RIESGO_VIDA }

    public record Alarma(Tipo tipo, String mensaje) {}

    private static final List<String> RIESGO_VIDA = List.of(
            "suicid", "quitarme la vida", "matarme", "no quiero vivir", "hacerme dano", "lastimarme",
            "acabar con todo", "sobredosis", "desaparecer para siempre");

    private static final List<String> EMERGENCIA = List.of(
            "dolor de pecho", "dolor en el pecho", "opresion en el pecho", "presion en el pecho",
            "no puedo respirar", "dificultad para respirar", "me falta el aire", "me ahogo",
            "desmay", "perdi el conocimiento", "inconsciente", "convulsi",
            "sangrado abundante", "mucha sangre", "vomito con sangre", "vomitando sangre", "heces negras",
            "no puedo mover", "cara chueca", "cara caida", "no puedo hablar", "paralisis", "se me durmio medio cuerpo",
            "envenen", "reaccion alergica grave", "se me cierra la garganta", "labios morados",
            "peor dolor de cabeza de mi vida", "rigidez de cuello");

    static final String MENSAJE_RIESGO_VIDA = """
            Gracias por decírmelo; lo que sientes es importante y no tienes que enfrentarlo solo/a. \
            Si estás en peligro inmediato, llama al 911. También puedes llamar gratis y en cualquier momento \
            a la Línea de la Vida: 800 911 2000. He marcado tu evaluación como prioritaria para que un médico \
            la revise lo antes posible. ¿Hay alguien de confianza cerca de ti que pueda acompañarte ahora?""";

    static final String MENSAJE_EMERGENCIA = """
            Lo que describes puede ser una emergencia. Llama al 911 o acude de inmediato al servicio de \
            urgencias más cercano; no esperes la respuesta de este asistente. He marcado tu evaluación como \
            URGENTE para que un médico la revise en cuanto sea posible.""";

    public Optional<Alarma> detectar(String texto) {
        String t = normalizar(texto);
        if (RIESGO_VIDA.stream().anyMatch(t::contains)) {
            return Optional.of(new Alarma(Tipo.RIESGO_VIDA, MENSAJE_RIESGO_VIDA));
        }
        if (EMERGENCIA.stream().anyMatch(t::contains)) {
            return Optional.of(new Alarma(Tipo.EMERGENCIA_MEDICA, MENSAJE_EMERGENCIA));
        }
        return Optional.empty();
    }

    public static String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
