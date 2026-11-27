import { Component, Pipe, PipeTransform, input } from '@angular/core';
import { Urgencia } from '../core/models';

const ETIQUETAS: Record<string, string> = {
  // urgencia
  BAJA: 'Baja', MEDIA: 'Media', ALTA: 'Alta', URGENTE: 'Urgente',
  // evaluación
  EN_CHAT: 'En conversación', PENDIENTE_REVISION: 'En revisión médica', REVISADA: 'Revisada', CERRADA: 'Cerrada',
  // cita
  PROGRAMADA: 'Programada', EN_CURSO: 'En consulta', ATENDIDA: 'Atendida', CANCELADA: 'Cancelada', NO_ASISTIO: 'No asistió',
  // estado del paciente
  MEJORA: 'Mejora', ESTABLE: 'Estable', EMPEORA: 'Empeora',
  // revisión
  CONFIRMA: 'Confirma la evaluación', MODIFICA: 'Modifica la evaluación', DESCARTA: 'Descarta la evaluación',
  // bitácora
  INICIO_SESION: 'Inicio de sesión', VER_EXPEDIENTE: 'Consultó expediente', VER_EVALUACION: 'Consultó evaluación',
  REVISAR_EVALUACION: 'Revisó evaluación', REGISTRAR_SEGUIMIENTO: 'Registró seguimiento', AGENDAR_CITA: 'Agendó cita',
  ACTUALIZAR_CITA: 'Actualizó cita', ALTA_MEDICO: 'Alta de médico', CAMBIAR_ESTADO_MEDICO: 'Cambio de estado de médico',
};

@Pipe({ name: 'etiqueta' })
export class EtiquetaPipe implements PipeTransform {
  transform(valor: string | null | undefined): string {
    return valor ? (ETIQUETAS[valor] ?? valor) : '—';
  }
}

export const ACCIONES_BITACORA = [
  'INICIO_SESION', 'VER_EXPEDIENTE', 'VER_EVALUACION', 'REVISAR_EVALUACION',
  'REGISTRAR_SEGUIMIENTO', 'AGENDAR_CITA', 'ACTUALIZAR_CITA',
];

/** Etiqueta de color para el nivel de urgencia. */
@Component({
  selector: 'app-urgencia',
  imports: [EtiquetaPipe],
  template: `@if (nivel()) {
    <span class="chip" [class]="'chip u-' + nivel()">{{ nivel() | etiqueta }}</span>
  } @else {
    <span class="chip">Sin clasificar</span>
  }`,
})
export class UrgenciaChip {
  readonly nivel = input<Urgencia | null>(null);
}

/** Etiqueta neutra para estados (cita, evaluación, paciente). */
@Component({
  selector: 'app-estado',
  imports: [EtiquetaPipe],
  template: `<span class="chip" [class]="'chip e-' + valor()">{{ valor() | etiqueta }}</span>`,
})
export class EstadoChip {
  readonly valor = input<string | null>(null);
}
