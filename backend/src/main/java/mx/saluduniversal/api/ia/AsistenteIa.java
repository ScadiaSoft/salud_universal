package mx.saluduniversal.api.ia;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import mx.saluduniversal.api.dominio.AutorMensaje;
import mx.saluduniversal.api.dominio.MensajeChat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Fachada del asistente: usa Claude si hay clave configurada y, si no (o si falla), el motor de reglas.
 */
@Service
public class AsistenteIa {

    private static final Logger log = LoggerFactory.getLogger(AsistenteIa.class);
    private static final Set<String> URGENCIAS = Set.of("BAJA", "MEDIA", "ALTA", "URGENTE");

    private static final String PROMPT_ENTREVISTA = """
            Eres el asistente de pre-evaluación de la plataforma SALUD UNIVERSAL (México). Tu trabajo es \
            entrevistar al paciente para que un médico revise su caso después. Reglas:
            - Responde siempre en español, con calidez y en máximo 3 frases.
            - Haz UNA sola pregunta por turno. Cubre: motivo, inicio y evolución, intensidad (1-10), \
            síntomas asociados, factores que mejoran o empeoran y medicamentos tomados.
            - No des diagnósticos, no recetes medicamentos ni dosis.
            - Si detectas signos de alarma, indica llamar al 911 o acudir a urgencias de inmediato.
            - Cuando tengas suficiente información (normalmente 5 o 6 preguntas), agradece y pide al paciente \
            que pulse «Finalizar evaluación» para enviar su caso al médico.
            Datos del expediente:
            %s""";

    private static final String PROMPT_EVALUACION = """
            Eres un asistente clínico que prepara una pre-evaluación para que la revise un médico. A partir del \
            expediente y la entrevista, responde ÚNICAMENTE con un objeto JSON válido (sin texto adicional) con \
            estas claves:
            "urgencia": una de BAJA | MEDIA | ALTA | URGENTE,
            "resumen": resumen clínico breve y objetivo para el médico (máx. 80 palabras),
            "sintomas": lista de síntomas referidos,
            "posiblesCausas": lista corta de diagnósticos diferenciales a considerar (solo para el médico),
            "recomendaciones": recomendaciones generales y seguras para el paciente, sin medicamentos ni dosis,
            "signosAlarma": signos que, si aparecen, requieren acudir a urgencias,
            "especialidadSugerida": especialidad médica sugerida.
            Expediente:
            %s""";

    private final ClienteClaude claude;
    private final MotorReglas reglas;
    private final ObjectMapper json;

    public AsistenteIa(ClienteClaude claude, MotorReglas reglas, ObjectMapper json) {
        this.claude = claude;
        this.reglas = reglas;
        this.json = json;
    }

    public String saludo(ContextoPaciente ctx) {
        return "Hola " + ctx.primerNombre() + ", soy el asistente de Salud Universal. Te haré algunas preguntas "
                + "para preparar tu evaluación, que después revisará un médico. No sustituyo una consulta médica: "
                + "si tienes una emergencia, llama al 911. ¿Qué molestia o síntoma te trae hoy?";
    }

    public String responder(ContextoPaciente ctx, List<MensajeChat> historial) {
        if (claude.disponible()) {
            try {
                return claude.completar(PROMPT_ENTREVISTA.formatted(ctx.paraPrompt()), conversacion(historial), 400);
            } catch (RuntimeException ex) {
                log.warn("Fallo la IA en la entrevista; se usa el motor de reglas: {}", ex.getMessage());
            }
        }
        return reglas.responder(historial);
    }

    public ResultadoIa evaluar(ContextoPaciente ctx, List<MensajeChat> historial, boolean alarma) {
        ResultadoIa resultado = null;
        if (claude.disponible()) {
            try {
                StringBuilder transcripcion = new StringBuilder();
                for (MensajeChat m : historial) {
                    transcripcion.append(m.getAutor() == AutorMensaje.PACIENTE ? "Paciente: " : "Asistente: ")
                            .append(m.getContenido()).append('\n');
                }
                String texto = claude.completar(PROMPT_EVALUACION.formatted(ctx.paraPrompt()),
                        List.of(new ClienteClaude.Mensaje("user", "Entrevista:\n" + transcripcion)), 1200);
                int ini = texto.indexOf('{');
                int fin = texto.lastIndexOf('}');
                resultado = json.readValue(texto.substring(ini, fin + 1), ResultadoIa.class).conMotor("claude");
            } catch (RuntimeException ex) {
                log.warn("Fallo la IA en la evaluación; se usa el motor de reglas: {}", ex.getMessage());
            }
        }
        if (resultado == null) resultado = reglas.evaluar(ctx, historial, alarma).conMotor("reglas");

        String urgencia = resultado.urgencia() == null ? "" : resultado.urgencia().trim().toUpperCase();
        if (!URGENCIAS.contains(urgencia)) urgencia = "MEDIA";
        if (alarma) urgencia = "URGENTE";
        return resultado.conUrgencia(urgencia);
    }

    /** La API exige que la conversación empiece con el usuario y alterne turnos. */
    private static List<ClienteClaude.Mensaje> conversacion(List<MensajeChat> historial) {
        List<ClienteClaude.Mensaje> salida = new ArrayList<>();
        for (MensajeChat m : historial) {
            String rol = m.getAutor() == AutorMensaje.PACIENTE ? "user" : "assistant";
            if (salida.isEmpty() && rol.equals("assistant")) continue;
            if (!salida.isEmpty() && salida.getLast().role().equals(rol)) {
                ClienteClaude.Mensaje previo = salida.removeLast();
                salida.add(new ClienteClaude.Mensaje(rol, previo.content() + "\n" + m.getContenido()));
            } else {
                salida.add(new ClienteClaude.Mensaje(rol, m.getContenido()));
            }
        }
        return salida;
    }
}
