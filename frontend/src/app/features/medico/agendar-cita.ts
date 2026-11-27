import { Component, inject, input, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MedicoApi } from '../../core/api';
import { Cita } from '../../core/models';
import { Notificador } from '../../shared/notificador';

/** Formulario compacto para agendar una cita de seguimiento. */
@Component({
  selector: 'app-agendar-cita',
  imports: [ReactiveFormsModule, MatFormFieldModule, MatInputModule, MatDatepickerModule, MatSelectModule, MatButtonModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="agendar()">
      <div class="rejilla">
        <mat-form-field appearance="outline">
          <mat-label>Fecha</mat-label>
          <input matInput [matDatepicker]="dp" formControlName="fecha" [min]="hoy" />
          <mat-datepicker-toggle matIconSuffix [for]="dp" />
          <mat-datepicker #dp />
          <mat-error>Elige una fecha</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Hora</mat-label>
          <input matInput type="time" formControlName="hora" step="900" />
          <mat-error>Indica la hora</mat-error>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Duración</mat-label>
          <mat-select formControlName="duracion">
            @for (d of [15, 30, 45, 60]; track d) { <mat-option [value]="d">{{ d }} min</mat-option> }
          </mat-select>
        </mat-form-field>
      </div>
      <mat-form-field appearance="outline" class="ancho">
        <mat-label>Motivo</mat-label>
        <input matInput formControlName="motivo" maxlength="250" />
      </mat-form-field>
      <button mat-flat-button type="submit" [disabled]="enviando()">Agendar cita</button>
    </form>
  `,
})
export class AgendarCita {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  readonly pacienteId = input.required<number>();
  readonly evaluacionId = input<number | null>(null);
  readonly motivoInicial = input<string | null>(null);
  readonly agendada = output<Cita>();

  readonly hoy = new Date();
  readonly enviando = signal(false);
  readonly form = inject(FormBuilder).group({
    fecha: [null as Date | null, Validators.required],
    hora: ['09:00', Validators.required],
    duracion: [30],
    motivo: [''],
  });

  ngOnInit() {
    if (this.motivoInicial()) this.form.patchValue({ motivo: this.motivoInicial() });
  }

  agendar() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const [h, m] = (v.hora ?? '09:00').split(':').map(Number);
    const fecha = new Date(v.fecha!);
    fecha.setHours(h, m, 0, 0);
    this.enviando.set(true);
    this.api
      .agendarCita({
        pacienteId: this.pacienteId(),
        fechaHora: fecha.toISOString(),
        duracionMin: v.duracion ?? 30,
        motivo: v.motivo || null,
        evaluacionId: this.evaluacionId(),
      })
      .subscribe({
        next: (c) => {
          this.enviando.set(false);
          this.notificar.ok('Cita agendada');
          this.form.reset({ fecha: null, hora: '09:00', duracion: 30, motivo: '' });
          this.agendada.emit(c);
        },
        error: (e) => {
          this.enviando.set(false);
          this.notificar.error(e);
        },
      });
  }
}
