import { DatePipe } from '@angular/common';
import { Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { PacienteApi } from '../../core/api';
import { EvaluacionDetalle } from '../../core/models';
import { EstadoChip, UrgenciaChip } from '../../shared/etiquetas';
import { Notificador } from '../../shared/notificador';

@Component({
  selector: 'app-resultado-detalle',
  imports: [
    DatePipe, RouterLink, MatButtonModule, MatIconModule, MatExpansionModule, MatProgressSpinnerModule,
    UrgenciaChip, EstadoChip,
  ],
  templateUrl: './resultado-detalle.html',
})
export class ResultadoDetallePage {
  private api = inject(PacienteApi);
  private notificar = inject(Notificador);

  readonly id = input.required<string>();
  readonly detalle = signal<EvaluacionDetalle | null>(null);

  constructor() {
    effect(() => {
      this.api.evaluacion(Number(this.id())).subscribe({
        next: (d) => this.detalle.set(d),
        error: (e) => this.notificar.error(e),
      });
    });
  }
}
