import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from '../core/auth';
import { Rol } from '../core/models';

interface ItemMenu {
  ruta: string;
  icono: string;
  texto: string;
}

const MENU: Record<Rol, ItemMenu[]> = {
  PACIENTE: [
    { ruta: '/paciente/inicio', icono: 'dashboard', texto: 'Inicio' },
    { ruta: '/paciente/expediente', icono: 'folder_shared', texto: 'Mi expediente' },
    { ruta: '/paciente/asistente', icono: 'forum', texto: 'Asistente' },
    { ruta: '/paciente/resultados', icono: 'assignment', texto: 'Resultados y seguimiento' },
  ],
  MEDICO: [
    { ruta: '/medico/inicio', icono: 'dashboard', texto: 'Inicio' },
    { ruta: '/medico/citas', icono: 'event', texto: 'Citas de hoy' },
    { ruta: '/medico/evaluaciones', icono: 'psychology', texto: 'Evaluaciones IA' },
    { ruta: '/medico/pacientes', icono: 'groups', texto: 'Seguimiento de pacientes' },
  ],
  ADMIN: [
    { ruta: '/jefe/medicos', icono: 'badge', texto: 'Médicos' },
    { ruta: '/jefe/bitacora', icono: 'history', texto: 'Bitácora de médicos' },
  ],
};

const ROL_TEXTO: Record<Rol, string> = { PACIENTE: 'Paciente', MEDICO: 'Médico', ADMIN: 'Jefe de departamento' };

@Component({
  selector: 'app-shell',
  imports: [
    RouterOutlet, RouterLink, RouterLinkActive, MatSidenavModule, MatToolbarModule, MatListModule,
    MatIconModule, MatButtonModule, MatTooltipModule,
  ],
  templateUrl: './shell.html',
})
export class Shell {
  private auth = inject(AuthService);
  readonly usuario = this.auth.usuario;
  readonly movil = toSignal(
    inject(BreakpointObserver).observe('(max-width: 900px)').pipe(map((r) => r.matches)),
    { initialValue: false },
  );
  readonly menu = computed(() => MENU[this.usuario()?.rol ?? 'PACIENTE']);
  readonly rolTexto = computed(() => ROL_TEXTO[this.usuario()?.rol ?? 'PACIENTE']);
  readonly iniciales = computed(() =>
    (this.usuario()?.nombre ?? '?')
      .replace(/^(Dra?\.|Dr\.)\s*/i, '')
      .split(/\s+/)
      .slice(0, 2)
      .map((p) => p[0]?.toUpperCase() ?? '')
      .join(''),
  );

  salir() {
    this.auth.cerrarSesion();
  }
}
