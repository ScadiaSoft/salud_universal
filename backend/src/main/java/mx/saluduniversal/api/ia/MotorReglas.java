package mx.saluduniversal.api.ia;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mx.saluduniversal.api.dominio.AutorMensaje;
import mx.saluduniversal.api.dominio.MensajeChat;
import org.springframework.stereotype.Component;

/**
 * Motor local sin IA generativa: entrevista guiada y clasificación por palabras clave.
 * Se usa cuando no hay clave de API configurada o si el servicio de IA falla.
 */
@Component
public class MotorReglas {

    private static final List<String> PREGUNTAS = List.of(
            "Gracias. ¿Desde cuándo tienes estas molestias? ¿Empezaron de golpe o poco a poco?",
            "Del 1 al 10, ¿qué tan intensa es la molestia ahora? (1 = muy leve, 10 = la peor que has sentido)",
            "¿Has notado otros síntomas, como fiebre, náuseas, vómito, mareo, tos o cambios al orinar?",
            "¿Has tomado algún medicamento o remedio para esto? ¿Te ayudó?");

    static final String CIERRE = "Gracias, con esto tengo la información necesaria. Cuando quieras, pulsa "
            + "«Finalizar evaluación» y un médico revisará tu caso. Si los síntomas empeoran, acude a urgencias.";

    private static final Map<String, String> SINTOMAS = new LinkedHashMap<>();
    private static final Map<String, String> ESPECIALIDAD = new LinkedHashMap<>();

    static {
        SINTOMAS.put("fiebre", "Fiebre");
        SINTOMAS.put("calentura", "Fiebre");
        SINTOMAS.put("tos", "Tos");
        SINTOMAS.put("dolor de cabeza", "Cefalea");
        SINTOMAS.put("migrana", "Cefalea");
        SINTOMAS.put("dolor de estomago", "Dolor abdominal");
        SINTOMAS.put("dolor abdominal", "Dolor abdominal");
        SINTOMAS.put("dolor de panza", "Dolor abdominal");
        SINTOMAS.put("nausea", "Náuseas");
        SINTOMAS.put("vomit", "Vómito");
        SINTOMAS.put("diarrea", "Diarrea");
        SINTOMAS.put("mareo", "Mareo");
        SINTOMAS.put("garganta", "Dolor de garganta");
        SINTOMAS.put("mocos", "Congestión nasal");
        SINTOMAS.put("congestion", "Congestión nasal");
        SINTOMAS.put("ronchas", "Lesiones en piel");
        SINTOMAS.put("comezon", "Prurito");
        SINTOMAS.put("sarpullido", "Lesiones en piel");
        SINTOMAS.put("espalda", "Dolor de espalda");
        SINTOMAS.put("rodilla", "Dolor articular");
        SINTOMAS.put("cansancio", "Fatiga");
        SINTOMAS.put("ardor al orinar", "Disuria");
        SINTOMAS.put("ansiedad", "Ansiedad");
        SINTOMAS.put("no puedo dormir", "Insomnio");

        ESPECIALIDAD.put("piel", "Dermatología");
        ESPECIALIDAD.put("ronchas", "Dermatología");
        ESPECIALIDAD.put("sarpullido", "Dermatología");
        ESPECIALIDAD.put("ansiedad", "Psicología / Psiquiatría");
        ESPECIALIDAD.put("triste", "Psicología / Psiquiatría");
        ESPECIALIDAD.put("orinar", "Urología");
        ESPECIALIDAD.put("embaraz", "Ginecología y obstetricia");
        ESPECIALIDAD.put("menstrua", "Ginecología y obstetricia");
        ESPECIALIDAD.put("rodilla", "Traumatología y ortopedia");
        ESPECIALIDAD.put("fractura", "Traumatología y ortopedia");
        ESPECIALIDAD.put("ojo", "Oftalmología");
        ESPECIALIDAD.put("oido", "Otorrinolaringología");
    }

    public String responder(List<MensajeChat> historial) {
        long n = historial.stream().filter(m -> m.getAutor() == AutorMensaje.PACIENTE).count();
        if (n >= 1 && n <= PREGUNTAS.size()) return PREGUNTAS.get((int) n - 1);
        return CIERRE;
    }

    public ResultadoIa evaluar(ContextoPaciente ctx, List<MensajeChat> historial, boolean alarma) {
        List<String> respuestas = historial.stream()
                .filter(m -> m.getAutor() == AutorMensaje.PACIENTE).map(MensajeChat::getContenido).toList();
        String todo = DetectorAlarmas.normalizar(String.join(" ", respuestas));

        Integer intensidad = respuestas.size() >= 3 ? numero(respuestas.get(2)) : null;

        List<String> sintomas = new ArrayList<>();
        SINTOMAS.forEach((clave, nombre) -> {
            if (todo.contains(clave) && !sintomas.contains(nombre)) sintomas.add(nombre);
        });

        String urgencia;
        if (alarma) urgencia = "URGENTE";
        else if ((intensidad != null && intensidad >= 8) || todo.contains("sangre") || todo.contains("fiebre alta"))
            urgencia = "ALTA";
        else if ((intensidad != null && intensidad >= 5) || sintomas.contains("Fiebre") || sintomas.contains("Vómito")
                || sintomas.contains("Diarrea"))
            urgencia = "MEDIA";
        else urgencia = "BAJA";

        String especialidad = ESPECIALIDAD.entrySet().stream()
                .filter(e -> todo.contains(e.getKey())).map(Map.Entry::getValue).findFirst()
                .orElse("Medicina general");

        StringBuilder resumen = new StringBuilder(ctx.descripcion()).append(". ");
        resumen.append("Motivo: ").append(respuestas.isEmpty() ? "no especificado" : respuestas.get(0)).append(". ");
        if (respuestas.size() >= 2) resumen.append("Evolución: ").append(respuestas.get(1)).append(". ");
        if (intensidad != null) resumen.append("Intensidad referida: ").append(intensidad).append("/10. ");
        if (respuestas.size() >= 4) resumen.append("Otros síntomas: ").append(respuestas.get(3)).append(". ");
        if (respuestas.size() >= 5) resumen.append("Medicación tomada: ").append(respuestas.get(4)).append(".");

        List<String> recomendaciones = new ArrayList<>(List.of(
                "Mantente hidratado y descansa.",
                "Evita automedicarte; consulta con tu médico antes de tomar medicamentos nuevos.",
                "Si los síntomas empeoran o aparecen signos de alarma, acude a urgencias o llama al 911."));
        if (alarma) recomendaciones.addFirst("Busca atención de urgencias de inmediato.");

        return new ResultadoIa(urgencia, resumen.toString().trim(), sintomas,
                List.of("Clasificación automática por reglas: requiere valoración médica para orientar el diagnóstico."),
                recomendaciones,
                List.of("Dificultad para respirar", "Dolor en el pecho", "Fiebre mayor a 39 °C que no cede",
                        "Confusión o desmayo", "Sangrado abundante"),
                especialidad, "reglas", null);
    }

    private static Integer numero(String texto) {
        Matcher m = Pattern.compile("\\b(10|[1-9])\\b").matcher(texto);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }
}
