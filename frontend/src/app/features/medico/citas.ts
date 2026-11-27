import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { Cita, EstadoCita } from '../../core/models';
import { EstadoChip } from '../../shared/etiquetas';
import { fechaIso } from '../../shared/fechas';
import { Notificador } from '../../shared/notificador';

/** Visualización de las citas del día (por defecto, hoy). */
@Component({
  selector: 'app-citas',
  imports: [
    DatePipe, FormsModule, RouterLink, MatButtonModule, MatIconModule, MatMenuModule, MatDatepickerModule,
    MatFormFieldModule, MatInputModule, MatProgressSpinnerModule, EstadoChip,
  ],
  templateUrl: './citas.html',
})
export class CitasPage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  fecha = new Date();
  readonly citas = signal<Cita[] | null>(null);

  constructor() {
    this.cargar();
  }

  esHoy() {
    return fechaIso(this.fecha) === fechaIso(new Date());
  }

  mover(dias: number) {
    const d = new Date(this.fecha);
    d.setDate(d.getDate() + dias);
    this.fecha = d;
    this.cargar();
  }

  irHoy() {
    this.fecha = new Date();
    this.cargar();
  }

  cargar() {
    this.citas.set(null);
    this.api.citas(fechaIso(this.fecha)).subscribe({
      next: (c) => this.citas.set(c),
      error: (e) => {
        this.citas.set([]);
        this.notificar.error(e);
      },
    });
  }

  contar(estado: EstadoCita) {
    return (this.citas() ?? []).filter((c) => c.estado === estado).length;
  }

  cambiar(c: Cita, estado: EstadoCita) {
    this.api.cambiarEstadoCita(c.id, estado).subscribe({
      next: (n) => this.citas.update((l) => (l ?? []).map((x) => (x.id === n.id ? n : x))),
      error: (e) => this.notificar.error(e),
    });
  }
}
