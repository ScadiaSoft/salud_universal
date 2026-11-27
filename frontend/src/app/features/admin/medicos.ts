import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatTableModule } from '@angular/material/table';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import { AdminApi } from '../../core/api';
import { AdminResumen, Medico } from '../../core/models';
import { Notificador } from '../../shared/notificador';
import { AltaMedicoDialog } from './alta-medico';

/** Alta y control de médicos del departamento. */
@Component({
  selector: 'app-medicos',
  imports: [
    DatePipe, RouterLink, MatTableModule, MatButtonModule, MatIconModule, MatSlideToggleModule, MatTooltipModule,
    MatFormFieldModule, MatInputModule, MatProgressSpinnerModule,
  ],
  templateUrl: './medicos.html',
})
export class MedicosPage {
  private api = inject(AdminApi);
  private dialog = inject(MatDialog);
  private notificar = inject(Notificador);

  readonly medicos = signal<Medico[] | null>(null);
  readonly resumen = signal<AdminResumen | null>(null);
  readonly busqueda = signal('');
  readonly columnas = ['nombre', 'especialidad', 'cedula', 'contacto', 'acceso', 'activo', 'acciones'];
  readonly filtrados = computed(() => {
    const q = this.busqueda().trim().toLowerCase();
    return (this.medicos() ?? []).filter(
      (m) => !q || `${m.nombre} ${m.especialidad} ${m.cedulaProfesional} ${m.correo}`.toLowerCase().includes(q),
    );
  });

  constructor() {
    this.cargar();
  }

  cargar() {
    this.api.medicos().subscribe({ next: (m) => this.medicos.set(m), error: (e) => this.notificar.error(e) });
    this.api.resumen().subscribe({ next: (r) => this.resumen.set(r) });
  }

  alta() {
    this.dialog
      .open(AltaMedicoDialog, { width: '640px', maxWidth: '95vw' })
      .afterClosed()
      .subscribe((m?: Medico) => {
        if (m) {
          this.notificar.ok(`${m.nombre} fue dado de alta`);
          this.cargar();
        }
      });
  }

  cambiarActivo(m: Medico, activo: boolean) {
    this.api.cambiarActivo(m.id, activo).subscribe({
      next: (n) => {
        this.medicos.update((l) => (l ?? []).map((x) => (x.id === n.id ? n : x)));
        this.notificar.ok(activo ? 'Acceso reactivado' : 'Acceso desactivado');
        this.api.resumen().subscribe({ next: (r) => this.resumen.set(r) });
      },
      error: (e) => {
        this.notificar.error(e);
        this.medicos.update((l) => [...(l ?? [])]);
      },
    });
  }
}
