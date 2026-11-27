import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map } from 'rxjs';
import {
  AdminResumen, AltaMedico, Chat, ChatRespuesta, Cita, CitaRequest, EstadoCita, EvaluacionDetalle,
  EvaluacionResumen, Expediente, ExpedienteUpdate, Medico, MedicoDashboard, PacienteDashboard,
  PacienteDetalle, PacienteResumen, RegistroBitacora, Revision, DecisionRevision, Seguimiento,
  SeguimientoRequest, Urgencia,
} from './models';

/** Base de la API. En web se usa el proxy de `ng serve`; en la app móvil se cambiará por la URL pública. */
export const API = '/api';

@Injectable({ providedIn: 'root' })
export class PacienteApi {
  private http = inject(HttpClient);
  private base = `${API}/paciente`;

  dashboard() { return this.http.get<PacienteDashboard>(`${this.base}/dashboard`); }
  expediente() { return this.http.get<Expediente>(`${this.base}/expediente`); }
  actualizarExpediente(datos: ExpedienteUpdate) { return this.http.put<Expediente>(`${this.base}/expediente`, datos); }
  citas() { return this.http.get<Cita[]>(`${this.base}/citas`); }
  seguimientos() { return this.http.get<Seguimiento[]>(`${this.base}/seguimientos`); }
  evaluaciones() { return this.http.get<EvaluacionResumen[]>(`${this.base}/evaluaciones`); }
  evaluacion(id: number) { return this.http.get<EvaluacionDetalle>(`${this.base}/evaluaciones/${id}`); }

  /** Devuelve null si no hay una conversación abierta (204). */
  chatActivo() {
    return this.http.get<Chat>(`${this.base}/chat`, { observe: 'response' }).pipe(map((r) => r.body ?? null));
  }
  iniciarChat() { return this.http.post<Chat>(`${this.base}/chat`, {}); }
  enviarMensaje(id: number, contenido: string) {
    return this.http.post<ChatRespuesta>(`${this.base}/chat/${id}/mensajes`, { contenido });
  }
  finalizarChat(id: number) { return this.http.post<EvaluacionResumen>(`${this.base}/chat/${id}/finalizar`, {}); }
}

@Injectable({ providedIn: 'root' })
export class MedicoApi {
  private http = inject(HttpClient);
  private base = `${API}/medico`;

  dashboard() { return this.http.get<MedicoDashboard>(`${this.base}/dashboard`); }
  citas(fecha?: string) {
    const params = fecha ? new HttpParams().set('fecha', fecha) : undefined;
    return this.http.get<Cita[]>(`${this.base}/citas`, { params });
  }
  agendarCita(req: CitaRequest) { return this.http.post<Cita>(`${this.base}/citas`, req); }
  cambiarEstadoCita(id: number, estado: EstadoCita, notas?: string) {
    return this.http.patch<Cita>(`${this.base}/citas/${id}`, { estado, notas: notas ?? null });
  }
  evaluaciones(filtro: 'pendientes' | 'revisadas') {
    return this.http.get<EvaluacionResumen[]>(`${this.base}/evaluaciones`, { params: { filtro } });
  }
  evaluacion(id: number) { return this.http.get<EvaluacionDetalle>(`${this.base}/evaluaciones/${id}`); }
  revisar(id: number, decision: DecisionRevision, nota: string, urgencia: Urgencia | null) {
    return this.http.post<EvaluacionResumen>(`${this.base}/evaluaciones/${id}/revision`, { decision, nota, urgencia });
  }
  pacientes() { return this.http.get<PacienteResumen[]>(`${this.base}/pacientes`); }
  paciente(id: number) { return this.http.get<PacienteDetalle>(`${this.base}/pacientes/${id}`); }
  registrarSeguimiento(pacienteId: number, req: SeguimientoRequest) {
    return this.http.post<Seguimiento>(`${this.base}/pacientes/${pacienteId}/seguimientos`, req);
  }
}

@Injectable({ providedIn: 'root' })
export class AdminApi {
  private http = inject(HttpClient);
  private base = `${API}/admin`;

  resumen() { return this.http.get<AdminResumen>(`${this.base}/resumen`); }
  medicos() { return this.http.get<Medico[]>(`${this.base}/medicos`); }
  altaMedico(req: AltaMedico) { return this.http.post<Medico>(`${this.base}/medicos`, req); }
  cambiarActivo(id: number, activo: boolean) {
    return this.http.patch<Medico>(`${this.base}/medicos/${id}/activo`, { activo });
  }
  bitacora(filtros: { medicoId?: number | null; desde?: string; hasta?: string; accion?: string | null }) {
    let params = new HttpParams();
    if (filtros.medicoId) params = params.set('medicoId', filtros.medicoId);
    if (filtros.desde) params = params.set('desde', filtros.desde);
    if (filtros.hasta) params = params.set('hasta', filtros.hasta);
    if (filtros.accion) params = params.set('accion', filtros.accion);
    return this.http.get<RegistroBitacora[]>(`${this.base}/bitacora`, { params });
  }
}

export type { Revision };
