import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { mensajeError } from '../core/auth';

@Injectable({ providedIn: 'root' })
export class Notificador {
  private snack = inject(MatSnackBar);

  ok(mensaje: string) {
    this.snack.open(mensaje, 'Cerrar', { duration: 3500, panelClass: 'snack-ok' });
  }

  error(err: unknown, porDefecto?: string) {
    this.snack.open(mensajeError(err, porDefecto), 'Cerrar', { duration: 6000, panelClass: 'snack-error' });
  }
}
