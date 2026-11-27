import { DatePipe } from '@angular/common';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { AdminApi } from '../../core/api';
import { Medico, RegistroBitacora } from '../../core/models';
import { ACCIONES_BITACORA, EtiquetaPipe } from '../../shared/etiquetas';
import { fechaIso } from '../../shared/fechas';
import { Notificador } from '../../shared/notificador';

/** Bitácora de actividad de los médicos (accesos a expedientes, revisiones, citas, etc.). */
@Component({
  selector: 'app-bitacora',
  imports: [
    DatePipe, ReactiveFormsModule, MatTableModule, MatFormFieldModule, MatSelectModule, MatInputModule,
    MatDatepickerModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule, EtiquetaPipe,
  ],
  templateUrl: './bitacora.html',
})
export class BitacoraPage {
  private api = inject(AdminApi);
  private notificar = inject(Notificador);

  /** ?medico=ID desde la lista de médicos. */
  readonly medico = input<string | undefined>();

  readonly medicos = signal<Medico[]>([]);
  readonly registros = signal<RegistroBitacora[] | null>(null);
  readonly acciones = ACCIONES_BITACORA;
  readonly columnas = ['fecha', 'medico', 'accion', 'detalle'];

  readonly filtros = inject(FormBuilder).group({
    medicoId: [null as number | null],
    accion: [null as string | null],
    desde: [new Date(Date.now() - 7 * 86_400_000)],
    hasta: [new Date()],
  });

  ngOnInit() {
    const m = Number(this.medico());
    if (m) this.filtros.patchValue({ medicoId: m });
    this.api.medicos().subscribe({ next: (l) => this.medicos.set(l) });
    this.buscar();
  }

  buscar() {
    const f = this.filtros.getRawValue();
    this.registros.set(null);
    this.api
      .bitacora({
        medicoId: f.medicoId,
        accion: f.accion,
        desde: f.desde ? fechaIso(f.desde) : undefined,
        hasta: f.hasta ? fechaIso(f.hasta) : undefined,
      })
      .subscribe({
        next: (r) => this.registros.set(r),
        error: (e) => {
          this.registros.set([]);
          this.notificar.error(e);
        },
      });
  }

  exportarCsv() {
    const filas = this.registros() ?? [];
    const esc = (s: unknown) => `"${String(s ?? '').replace(/"/g, '""')}"`;
    const csv = [
      ['Fecha', 'Médico', 'Acción', 'Entidad', 'ID', 'Detalle'].join(','),
      ...filas.map((r) =>
        [new Date(r.fecha).toLocaleString('es-MX'), r.nombre, r.accion, r.entidad, r.entidadId, r.detalle].map(esc).join(','),
      ),
    ].join('\n');
    const url = URL.createObjectURL(new Blob(['﻿' + csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `bitacora-medicos-${fechaIso(new Date())}.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }
}
