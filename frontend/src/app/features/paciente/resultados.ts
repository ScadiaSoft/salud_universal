import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTabsModule } from '@angular/material/tabs';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { PacienteApi } from '../../core/api';
import { EvaluacionResumen, Seguimiento } from '../../core/models';
import { EstadoChip, EtiquetaPipe, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

/** Consulta de resultados (evaluaciones revisadas) y seguimiento médico. */
@Component({
  selector: 'app-resultados',
  imports: [DatePipe, RouterLink, MatTabsModule, MatIconModule, MatButtonModule, UrgenciaChip, EstadoChip, EtiquetaPipe],
  templateUrl: './resultados.html',
})
export class ResultadosPage {
  private api = inject(PacienteApi);
  private notificar = inject(Notificador);

  readonly evaluaciones = signal<EvaluacionResumen[] | null>(null);
  readonly seguimientos = signal<Seguimiento[]>([]);

  constructor() {
    forkJoin({ e: this.api.evaluaciones(), s: this.api.seguimientos() }).subscribe({
      next: ({ e, s }) => {
        this.evaluaciones.set(e);
        this.seguimientos.set(s);
      },
      error: (err) => this.notificar.error(err),
    });
  }
}
