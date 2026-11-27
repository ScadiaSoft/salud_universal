import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import { AuthService, mensajeError } from '../../core/auth';
import { fechaIso } from '../../shared/fechas';

@Component({
  selector: 'app-registro',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatSelectModule, MatDatepickerModule, MatCheckboxModule,
  ],
  templateUrl: './registro.html',
})
export class Registro {
  private auth = inject(AuthService);
  private router = inject(Router);

  readonly hoy = new Date();
  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);

  readonly form = inject(FormBuilder).group({
    nombre: ['', [Validators.required, Validators.maxLength(120)]],
    correo: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(8)]],
    fechaNacimiento: [null as Date | null, Validators.required],
    sexo: [null as string | null],
    aviso: [false, Validators.requiredTrue],
  });

  crear() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const v = this.form.getRawValue();
    this.enviando.set(true);
    this.error.set(null);
    this.auth
      .registrar({
        nombre: v.nombre!.trim(),
        correo: v.correo!.trim(),
        password: v.password!,
        fechaNacimiento: fechaIso(v.fechaNacimiento!),
        sexo: v.sexo,
      })
      .subscribe({
        next: () => this.router.navigateByUrl('/paciente/expediente'),
        error: (e) => {
          this.error.set(mensajeError(e, 'No fue posible crear la cuenta.'));
          this.enviando.set(false);
        },
      });
  }
}
