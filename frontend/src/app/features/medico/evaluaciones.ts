import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { MedicoApi } from '../../core/api';
import { EvaluacionResumen } from '../../core/models';
import { EstadoChip, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

/** Bandeja de pre-evaluaciones generadas por la IA, ordenadas por urgencia. */
@Component({
  selector: 'app-evaluaciones',
  imports: [DatePipe, RouterLink, MatButtonToggleModule, MatIconModule, MatProgressSpinnerModule, UrgenciaChip, EstadoChip],
  templateUrl: './evaluaciones.html',
})
export class EvaluacionesPage {
  private api = inject(MedicoApi);
  private notificar = inject(Notificador);

  readonly filtro = signal<'pendientes' | 'revisadas'>('pendientes');
  readonly lista = signal<EvaluacionResumen[] | null>(null);

  constructor() {
    this.cargar();
  }

  cambiarFiltro(f: 'pendientes' | 'revisadas') {
    this.filtro.set(f);
    this.cargar();
  }

  private cargar() {
    this.lista.set(null);
    this.api.evaluaciones(this.filtro()).subscribe({
      next: (l) => this.lista.set(l),
      error: (e) => {
        this.lista.set([]);
        this.notificar.error(e);
      },
    });
  }
}
