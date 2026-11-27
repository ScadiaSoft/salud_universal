import { Component, inject, isDevMode, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { AuthService, mensajeError } from '../../core/auth';

/** Inicio de sesión único: redirige al paciente, médico o jefe de departamento según su rol. */
@Component({
  selector: 'app-login',
  imports: [
    ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './login.html',
})
export class Login {
  private auth = inject(AuthService);
  private router = inject(Router);

  readonly verPassword = signal(false);
  readonly enviando = signal(false);
  readonly error = signal<string | null>(null);
  readonly desarrollo = isDevMode();

  readonly form = inject(FormBuilder).nonNullable.group({
    correo: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });

  readonly cuentasDemo = [
    { texto: 'Paciente', correo: 'paciente@demo.mx', password: 'Paciente2026!' },
    { texto: 'Médico', correo: 'dra.lopez@saluduniversal.mx', password: 'Medico2026!' },
    { texto: 'Jefe de depto.', correo: 'jefe@saluduniversal.mx', password: 'Jefe2026!' },
  ];

  usarDemo(c: { correo: string; password: string }) {
    this.form.setValue({ correo: c.correo, password: c.password });
  }

  entrar() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.enviando.set(true);
    this.error.set(null);
    const { correo, password } = this.form.getRawValue();
    this.auth.login(correo, password).subscribe({
      next: () => this.router.navigateByUrl(this.auth.rutaInicio()),
      error: (e) => {
        this.error.set(mensajeError(e, 'No fue posible iniciar sesión.'));
        this.enviando.set(false);
      },
    });
  }
}
