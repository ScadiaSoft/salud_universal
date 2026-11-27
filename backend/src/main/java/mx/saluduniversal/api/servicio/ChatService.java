package mx.saluduniversal.api.servicio;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import mx.saluduniversal.api.dominio.*;
import mx.saluduniversal.api.dto.ClinicaDtos.*;
import mx.saluduniversal.api.ia.AsistenteIa;
import mx.saluduniversal.api.ia.ContextoPaciente;
import mx.saluduniversal.api.ia.DetectorAlarmas;
import mx.saluduniversal.api.ia.ResultadoIa;
import mx.saluduniversal.api.repositorio.EvaluacionRepository;
import mx.saluduniversal.api.repositorio.MensajeChatRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conversación del paciente con el asistente y cierre de la pre-evaluación. */
@Service
public class ChatService {

    /** Mínimo de respuestas del paciente antes de poder enviar la evaluación al médico. */
    static final int MINIMO_RESPUESTAS = 3;

    private final PacienteService pacientes;
    private final EvaluacionRepository evaluaciones;
    private final MensajeChatRepository mensajes;
    private final AsistenteIa asistente;
    private final DetectorAlarmas alarmas;
    private final AuditoriaService auditoria;
    private final Mapeo map;

    public ChatService(PacienteService pacientes, EvaluacionRepository evaluaciones, MensajeChatRepository mensajes,
                       AsistenteIa asistente, DetectorAlarmas alarmas, AuditoriaService auditoria, Mapeo map) {
        this.pacientes = pacientes;
        this.evaluaciones = evaluaciones;
        this.mensajes = mensajes;
        this.asistente = asistente;
        this.alarmas = alarmas;
        this.auditoria = auditoria;
        this.map = map;
    }

    @Transactional(readOnly = true)
    public Optional<ChatDto> activa(Long usuarioId) {
        Paciente p = pacientes.delUsuario(usuarioId);
        return evaluaciones.findFirstByPaciente_IdAndEstadoOrderByCreadoEnDesc(p.getId(), EstadoEvaluacion.EN_CHAT)
                .map(this::chat);
    }

    /** Devuelve la conversación abierta o crea una nueva con el saludo del asistente. */
    @Transactional
    public ChatDto iniciar(Long usuarioId) {
        Paciente p = pacientes.delUsuario(usuarioId);
        Optional<Evaluacion> abierta =
                evaluaciones.findFirstByPaciente_IdAndEstadoOrderByCreadoEnDesc(p.getId(), EstadoEvaluacion.EN_CHAT);
        if (abierta.isPresent()) return chat(abierta.get());

        Evaluacion e = new Evaluacion();
        e.setPaciente(p);
        evaluaciones.save(e);
        guardar(e.getId(), AutorMensaje.IA, asistente.saludo(pacientes.contexto(p)));
        return chat(e);
    }

    @Transactional
    public ChatRespuestaDto enviar(Long usuarioId, Long evaluacionId, String contenido) {
        Evaluacion e = abiertaDelPaciente(usuarioId, evaluacionId);
        String texto = contenido.trim();
        MensajeChat delPaciente = guardar(e.getId(), AutorMensaje.PACIENTE, texto);
        if (e.getMotivo() == null) e.setMotivo(texto.length() > 250 ? texto.substring(0, 247) + "..." : texto);

        Optional<DetectorAlarmas.Alarma> alarma = alarmas.detectar(texto);
        String respuesta;
        if (alarma.isPresent()) {
            e.setAlarmaActivada(true);
            e.setUrgencia(Urgencia.URGENTE);
            respuesta = alarma.get().mensaje();
        } else {
            List<MensajeChat> historial = mensajes.findByEvaluacionIdOrderByIdAsc(e.getId());
            respuesta = asistente.responder(pacientes.contexto(e.getPaciente()), historial);
        }
        MensajeChat ia = guardar(e.getId(), AutorMensaje.IA, respuesta);
        return new ChatRespuestaDto(map.mensaje(delPaciente), map.mensaje(ia), alarma.isPresent(), puedeFinalizar(e));
    }

    @Transactional
    public EvaluacionResumenDto finalizar(Long usuarioId, Long evaluacionId) {
        Evaluacion e = abiertaDelPaciente(usuarioId, evaluacionId);
        if (!puedeFinalizar(e)) {
            throw Errores.invalido("Responde al menos " + MINIMO_RESPUESTAS
                    + " preguntas del asistente antes de enviar tu evaluación.");
        }
        List<MensajeChat> historial = mensajes.findByEvaluacionIdOrderByIdAsc(e.getId());
        ContextoPaciente ctx = pacientes.contexto(e.getPaciente());
        ResultadoIa resultado = asistente.evaluar(ctx, historial, e.isAlarmaActivada());

        e.setResultadoIa(map.aJson(resultado));
        e.setUrgencia(Urgencia.valueOf(resultado.urgencia()));
        e.setEstado(EstadoEvaluacion.PENDIENTE_REVISION);
        e.setFinalizadoEn(Instant.now());
        auditoria.registrar(usuarioId, AuditoriaService.FINALIZAR_EVALUACION, "EVALUACION", e.getId(),
                "Urgencia " + resultado.urgencia());
        return map.evaluacion(e);
    }

    private Evaluacion abiertaDelPaciente(Long usuarioId, Long evaluacionId) {
        Paciente p = pacientes.delUsuario(usuarioId);
        Evaluacion e = evaluaciones.findById(evaluacionId)
                .filter(x -> x.getPaciente().getId().equals(p.getId()))
                .orElseThrow(() -> Errores.noEncontrado("Evaluación"));
        if (e.getEstado() != EstadoEvaluacion.EN_CHAT) {
            throw Errores.conflicto("Esta evaluación ya fue enviada al médico.");
        }
        return e;
    }

    private boolean puedeFinalizar(Evaluacion e) {
        return e.isAlarmaActivada()
                || mensajes.countByEvaluacionIdAndAutor(e.getId(), AutorMensaje.PACIENTE) >= MINIMO_RESPUESTAS;
    }

    private MensajeChat guardar(Long evaluacionId, AutorMensaje autor, String contenido) {
        MensajeChat m = new MensajeChat();
        m.setEvaluacionId(evaluacionId);
        m.setAutor(autor);
        m.setContenido(contenido);
        return mensajes.save(m);
    }

    private ChatDto chat(Evaluacion e) {
        return new ChatDto(e.getId(), e.getEstado(), e.isAlarmaActivada(), puedeFinalizar(e),
                mensajes.findByEvaluacionIdOrderByIdAsc(e.getId()).stream().map(map::mensaje).toList());
    }
}
