import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { DecisionRevision, EvaluacionDetalle, Urgencia } from '../../core/models';
import { EstadoChip, EtiquetaPipe, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';
import { AgendarCita } from './agendar-cita';

/** El médico recibe la evaluación de la IA, la confirma / modifica / descarta y agenda seguimiento. */
@Component({
  selector: 'app-evaluacion-detalle',
  imports: [
    DatePipe, RouterLink, ReactiveFormsModule, MatButtonModule, MatButtonToggleModule, MatIconModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatExpansionModule, MatProgressSpinnerModule,
    UrgenciaChip, EstadoChip, EtiquetaPipe, AgendarCita,
  ],
  templateUrl: './evaluacion-detalle.html',
})
export class EvaluacionDetallePage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  readonly id = input.required<string>();
  readonly detalle = signal<EvaluacionDetalle | null>(null);
  readonly enviando = signal(false);
  readonly niveles: Urgencia[] = ['BAJA', 'MEDIA', 'ALTA', 'URGENTE'];

  readonly form = inject(FormBuilder).group({
    decision: ['CONFIRMA' as DecisionRevision, Validators.required],
    urgencia: [null as Urgencia | null],
    nota: ['', [Validators.required, Validators.maxLength(4000)]],
  });

  constructor() {
    effect(() => this.cargar(Number(this.id())));
  }

  private cargar(id: number) {
    this.api.evaluacion(id).subscribe({
      next: (d) => {
        this.detalle.set(d);
        this.form.patchValue({ urgencia: d.resumen.urgencia });
      },
      error: (e) => this.notificar.error(e),
    });
  }

  pendiente() {
    return this.detalle()?.resumen.estado === 'PENDIENTE_REVISION';
  }

  enviarRevision() {
    const d = this.detalle();
    if (!d || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.enviando.set(true);
    this.api.revisar(d.resumen.id, v.decision!, v.nota!.trim(), v.decision === 'MODIFICA' ? v.urgencia : null).subscribe({
      next: () => {
        this.enviando.set(false);
        this.notificar.ok('Revisión registrada. El paciente ya puede consultarla.');
        this.form.patchValue({ nota: '' });
        this.cargar(d.resumen.id);
      },
      error: (e) => {
        this.enviando.set(false);
        this.notificar.error(e);
      },
    });
  }
}
