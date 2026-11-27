// Contratos de la API (espejo de los DTOs del backend).

export type Rol = 'PACIENTE' | 'MEDICO' | 'ADMIN';
export type Urgencia = 'BAJA' | 'MEDIA' | 'ALTA' | 'URGENTE';
export type EstadoEvaluacion = 'EN_CHAT' | 'PENDIENTE_REVISION' | 'REVISADA' | 'CERRADA';
export type EstadoCita = 'PROGRAMADA' | 'EN_CURSO' | 'ATENDIDA' | 'CANCELADA' | 'NO_ASISTIO';
export type EstadoPaciente = 'MEJORA' | 'ESTABLE' | 'EMPEORA';
export type DecisionRevision = 'CONFIRMA' | 'MODIFICA' | 'DESCARTA';

export interface Usuario {
  id: number;
  correo: string;
  rol: Rol;
  nombre: string;
}

export interface AuthResponse {
  token: string;
  usuario: Usuario;
}

export interface RegistroPaciente {
  nombre: string;
  correo: string;
  password: string;
  fechaNacimiento: string; // yyyy-MM-dd
  sexo: string | null;
}

export interface Expediente {
  id: number;
  nombre: string;
  correo: string | null;
  fechaNacimiento: string;
  edad: number | null;
  sexo: string | null;
  telefono: string | null;
  tipoSangre: string | null;
  contactoEmergencia: string | null;
  antecedentes: string | null;
  alergias: string | null;
  medicamentos: string | null;
}

export type ExpedienteUpdate = Pick<
  Expediente,
  'telefono' | 'tipoSangre' | 'contactoEmergencia' | 'antecedentes' | 'alergias' | 'medicamentos'
>;

export interface Cita {
  id: number;
  fechaHora: string;
  duracionMin: number;
  motivo: string | null;
  estado: EstadoCita;
  notas: string | null;
  pacienteId: number;
  pacienteNombre: string;
  pacienteEdad: number | null;
  medicoId: number;
  medicoNombre: string;
  especialidad: string;
  consultorio: string | null;
  evaluacionId: number | null;
}

export interface CitaRequest {
  pacienteId: number;
  fechaHora: string; // ISO
  duracionMin: number;
  motivo: string | null;
  evaluacionId: number | null;
}

export interface Mensaje {
  id: number;
  autor: 'PACIENTE' | 'IA';
  contenido: string;
  creadoEn: string;
}

export interface EvaluacionResumen {
  id: number;
  estado: EstadoEvaluacion;
  urgencia: Urgencia | null;
  motivo: string | null;
  resumen: string | null;
  alarmaActivada: boolean;
  creadoEn: string;
  finalizadoEn: string | null;
  pacienteId: number;
  pacienteNombre: string;
  pacienteEdad: number | null;
  medicoNombre: string | null;
}

export interface ResultadoIa {
  urgencia?: Urgencia;
  resumen?: string;
  sintomas?: string[];
  posiblesCausas?: string[];
  recomendaciones?: string[];
  signosAlarma?: string[];
  especialidadSugerida?: string;
  motor?: string;
  generadoEn?: string;
}

export interface Revision {
  id: number;
  decision: DecisionRevision;
  nota: string;
  medicoNombre: string;
  creadoEn: string;
}

export interface EvaluacionDetalle {
  resumen: EvaluacionResumen;
  resultadoIa: ResultadoIa;
  mensajes: Mensaje[];
  revisiones: Revision[];
  paciente: Expediente | null;
}

export interface Chat {
  evaluacionId: number;
  estado: EstadoEvaluacion;
  alarmaActivada: boolean;
  puedeFinalizar: boolean;
  mensajes: Mensaje[];
}

export interface ChatRespuesta {
  mensajePaciente: Mensaje;
  respuesta: Mensaje;
  alarma: boolean;
  puedeFinalizar: boolean;
}

export interface Seguimiento {
  id: number;
  nota: string;
  indicaciones: string | null;
  estadoPaciente: EstadoPaciente | null;
  proximaRevision: string | null;
  medicoNombre: string;
  evaluacionId: number | null;
  creadoEn: string;
}

export interface SeguimientoRequest {
  nota: string;
  indicaciones: string | null;
  estadoPaciente: EstadoPaciente | null;
  proximaRevision: string | null;
  evaluacionId: number | null;
}

export interface PacienteDashboard {
  nombre: string;
  proximaCita: Cita | null;
  ultimoSeguimiento: Seguimiento | null;
  evaluacionesRecientes: EvaluacionResumen[];
  totalEvaluaciones: number;
  enRevision: number;
  tieneChatActivo: boolean;
}

export interface MedicoDashboard {
  nombre: string;
  especialidad: string;
  citasHoy: number;
  citasPendientesHoy: number;
  evaluacionesPendientes: number;
  urgentesPendientes: number;
  pacientesEnSeguimiento: number;
  proximasCitas: Cita[];
  evaluacionesPrioritarias: EvaluacionResumen[];
}

export interface PacienteResumen {
  id: number;
  nombre: string;
  edad: number | null;
  sexo: string | null;
  ultimaUrgencia: Urgencia | null;
  ultimaEvaluacion: string | null;
  ultimoSeguimiento: string | null;
  estadoPaciente: EstadoPaciente | null;
  proximaCita: string | null;
}

export interface PacienteDetalle {
  expediente: Expediente;
  evaluaciones: EvaluacionResumen[];
  seguimientos: Seguimiento[];
  citas: Cita[];
}

export interface Medico {
  id: number;
  usuarioId: number;
  nombre: string;
  correo: string;
  especialidad: string;
  cedulaProfesional: string;
  telefono: string | null;
  consultorio: string | null;
  activo: boolean;
  creadoEn: string;
  ultimoAcceso: string | null;
}

export interface AltaMedico {
  nombre: string;
  correo: string;
  passwordTemporal: string;
  especialidad: string;
  cedulaProfesional: string;
  telefono: string | null;
  consultorio: string | null;
}

export interface RegistroBitacora {
  id: number;
  fecha: string;
  usuarioId: number;
  nombre: string;
  accion: string;
  entidad: string;
  entidadId: number | null;
  detalle: string | null;
}

export interface AdminResumen {
  totalMedicos: number;
  medicosActivos: number;
  accionesHoy: number;
  evaluacionesPendientes: number;
}
