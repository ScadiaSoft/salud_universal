import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { AdminApi } from '../../core/api';
import { AltaMedico, Medico } from '../../core/models';
import { mensajeError } from '../../core/auth';

export const ESPECIALIDADES = [
  'Medicina general', 'Medicina familiar', 'Medicina interna', 'Pediatría', 'Ginecología y obstetricia',
  'Cardiología', 'Dermatología', 'Endocrinología', 'Psiquiatría', 'Traumatología y ortopedia', 'Urgencias',
];

function passwordTemporal(): string {
  const abc = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789';
  const bytes = crypto.getRandomValues(new Uint8Array(10));
  return Array.from(bytes, (b) => abc[b % abc.length]).join('') + '!';
}

@Component({
  selector: 'app-alta-medico',
  imports: [ReactiveFormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButtonModule, MatIconModule],
  templateUrl: './alta-medico.html',
})
export class AltaMedicoDialog {
  private api = inject(AdminApi);
  private ref = inject(MatDialogRef<AltaMedicoDialog, Medico>);

  readonly especialidades = ESPECIALIDADES;
  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = inject(FormBuilder).nonNullable.group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    correo: ['', [Validators.required, Validators.email]],
    especialidad: ['Medicina general', Validators.required],
    cedulaProfesional: ['', [Validators.required, Validators.pattern(/^\d{7,8}$/)]],
    telefono: ['', Validators.pattern(/^[0-9 +()-]{7,20}$/)],
    consultorio: [''],
    passwordTemporal: [passwordTemporal(), [Validators.required, Validators.minLength(8)]],
  });

  regenerar() {
    this.form.controls.passwordTemporal.setValue(passwordTemporal());
  }

  guardar() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    const req: AltaMedico = { ...v, telefono: v.telefono || null, consultorio: v.consultorio || null };
    this.enviando.set(true);
    this.error.set(null);
    this.api.altaMedico(req).subscribe({
      next: (m) => this.ref.close(m),
      error: (e) => {
        this.enviando.set(false);
        this.error.set(mensajeError(e));
      },
    });
  }
}
