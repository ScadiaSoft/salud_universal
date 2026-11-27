import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { PacienteApi } from '../../core/api';
import { Cita, Expediente, ExpedienteUpdate } from '../../core/models';
import { EstadoChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

/** Expediente médico digital del paciente. */
@Component({
  selector: 'app-expediente',
  imports: [
    DatePipe, ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule,
    MatIconModule, MatProgressSpinnerModule, EstadoChip,
  ],
  templateUrl: './expediente.html',
})
export class ExpedientePage {
  private api = inject(PacienteApi);
  private notificar = inject(Notificador);

  readonly expediente = signal<Expediente | null>(null);
  readonly citas = signal<Cita[]>([]);
  readonly editando = signal(false);
  readonly guardando = signal(false);
  readonly tiposSangre = ['O+', 'O-', 'A+', 'A-', 'B+', 'B-', 'AB+', 'AB-'];

  readonly form = inject(FormBuilder).group({
    telefono: ['', [Validators.pattern(/^[0-9 +()-]{7,20}$/)]],
    tipoSangre: [null as string | null],
    contactoEmergencia: ['', Validators.maxLength(160)],
    antecedentes: ['', Validators.maxLength(4000)],
    alergias: ['', Validators.maxLength(2000)],
    medicamentos: ['', Validators.maxLength(2000)],
  });

  constructor() {
    this.api.expediente().subscribe({ next: (e) => this.expediente.set(e), error: (e) => this.notificar.error(e) });
    this.api.citas().subscribe({ next: (c) => this.citas.set(c) });
  }

  editar() {
    const e = this.expediente();
    if (!e) return;
    this.form.reset({
      telefono: e.telefono ?? '',
      tipoSangre: e.tipoSangre,
      contactoEmergencia: e.contactoEmergencia ?? '',
      antecedentes: e.antecedentes ?? '',
      alergias: e.alergias ?? '',
      medicamentos: e.medicamentos ?? '',
    });
    this.editando.set(true);
  }

  guardar() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.guardando.set(true);
    this.api.actualizarExpediente(this.form.getRawValue() as ExpedienteUpdate).subscribe({
      next: (e) => {
        this.expediente.set(e);
        this.editando.set(false);
        this.guardando.set(false);
        this.notificar.ok('Expediente actualizado');
      },
      error: (err) => {
        this.guardando.set(false);
        this.notificar.error(err);
      },
    });
  }
}
