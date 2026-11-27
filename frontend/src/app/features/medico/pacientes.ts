import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { PacienteResumen } from '../../core/models';
import { EstadoChip, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

@Component({
  selector: 'app-pacientes',
  imports: [DatePipe, RouterLink, MatFormFieldModule, MatInputModule, MatIconModule, MatProgressSpinnerModule, UrgenciaChip, EstadoChip],
  templateUrl: './pacientes.html',
})
export class PacientesPage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  readonly pacientes = signal<PacienteResumen[] | null>(null);
  readonly busqueda = signal('');
  readonly filtrados = computed(() => {
    const q = this.busqueda().trim().toLowerCase();
    return (this.pacientes() ?? []).filter((p) => !q || p.nombre.toLowerCase().includes(q));
  });

  constructor() {
    this.api.pacientes().subscribe({ next: (p) => this.pacientes.set(p), error: (e) => this.notificar.error(e) });
  }
}
