import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTabsModule } from '@angular/material/tabs';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { EstadoPaciente, PacienteDetalle } from '../../core/models';
import { EstadoChip, EtiquetaPipe, UrgenciaChip } from '../../shared/etiquetas';
import { fechaIso } from '../../shared/fechas';
import { Notificador } from '../../shared/notificador';
import { AgendarCita } from './agendar-cita';

/** Expediente del paciente para el médico, con su línea de seguimiento. */
@Component({
  selector: 'app-paciente-detalle',
  imports: [
    DatePipe, RouterLink, ReactiveFormsModule, MatButtonModule, MatButtonToggleModule, MatIconModule,
    MatFormFieldModule, MatInputModule, MatSelectModule, MatDatepickerModule, MatTabsModule,
    MatProgressSpinnerModule, UrgenciaChip, EstadoChip, EtiquetaPipe, AgendarCita,
  ],
  templateUrl: './paciente-detalle.html',
})
export class PacienteDetallePage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  readonly id = input.required<string>();
  readonly datos = signal<PacienteDetalle | null>(null);
  readonly guardando = signal(false);
  readonly manana = new Date(Date.now() + 86_400_000);

  readonly form = inject(FormBuilder).group({
    estadoPaciente: [null as EstadoPaciente | null],
    nota: ['', [Validators.required, Validators.maxLength(4000)]],
    indicaciones: ['', Validators.maxLength(4000)],
    proximaRevision: [null as Date | null],
    evaluacionId: [null as number | null],
  });

  constructor() {
    effect(() => this.cargar(Number(this.id())));
  }

  cargar(id: number) {
    this.api.paciente(id).subscribe({ next: (d) => this.datos.set(d), error: (e) => this.notificar.error(e) });
  }

  guardar() {
    const d = this.datos();
    if (!d || this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.guardando.set(true);
    this.api
      .registrarSeguimiento(d.expediente.id, {
        nota: v.nota!.trim(),
        indicaciones: v.indicaciones?.trim() || null,
        estadoPaciente: v.estadoPaciente,
        proximaRevision: v.proximaRevision ? fechaIso(v.proximaRevision) : null,
        evaluacionId: v.evaluacionId,
      })
      .subscribe({
        next: (s) => {
          this.guardando.set(false);
          this.datos.update((x) => (x ? { ...x, seguimientos: [s, ...x.seguimientos] } : x));
          this.form.reset({ estadoPaciente: null, nota: '', indicaciones: '', proximaRevision: null, evaluacionId: null });
          this.notificar.ok('Seguimiento registrado');
        },
        error: (e) => {
          this.guardando.set(false);
          this.notificar.error(e);
        },
      });
  }

  citaAgendada() {
    this.cargar(Number(this.id()));
  }
}
