import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { MedicoDashboard } from '../../core/models';
import { EstadoChip, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

@Component({
  selector: 'app-medico-dashboard',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, UrgenciaChip, EstadoChip],
  templateUrl: './dashboard.html',
})
export class MedicoDashboardPage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);
  readonly datos = signal<MedicoDashboard | null>(null);
  readonly hoy = new Date();

  constructor() {
    this.api.dashboard().subscribe({ next: (d) => this.datos.set(d), error: (e) => this.notificar.error(e) });
  }
}
