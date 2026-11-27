import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { PacienteApi } from '../../core/api';
import { PacienteDashboard } from '../../core/models';
import { EstadoChip, EtiquetaPipe, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

@Component({
  selector: 'app-paciente-dashboard',
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, UrgenciaChip, EstadoChip, EtiquetaPipe],
  templateUrl: './dashboard.html',
})
export class PacienteDashboardPage {
  private api = inject(PacienteApi);
  private notificar = inject(Notificador);
  readonly datos = signal<PacienteDashboard | null>(null);

  constructor() {
    this.api.dashboard().subscribe({ next: (d) => this.datos.set(d), error: (e) => this.notificar.error(e) });
  }

  saludo(): string {
    const h = new Date().getHours();
    return h < 12 ? 'Buenos días' : h < 19 ? 'Buenas tardes' : 'Buenas noches';
  }

  primerNombre(n: string) {
    return n.split(' ')[0];
  }
}
