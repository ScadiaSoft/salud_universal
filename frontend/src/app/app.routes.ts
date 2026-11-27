import { Routes } from '@angular/router';
import { invitado, soloRol } from './core/auth';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'login' },
  {
    path: 'login',
    canActivate: [invitado],
    title: 'Iniciar sesión · Salud Universal',
    loadComponent: () => import('./features/auth/login').then((m) => m.Login),
  },
  {
    path: 'registro',
    canActivate: [invitado],
    title: 'Crear cuenta · Salud Universal',
    loadComponent: () => import('./features/auth/registro').then((m) => m.Registro),
  },

  // ---------------- Paciente ----------------
  {
    path: 'paciente',
    loadComponent: () => import('./shared/shell').then((m) => m.Shell),
    canActivate: [soloRol('PACIENTE')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
      { path: 'inicio', title: 'Inicio', loadComponent: () => import('./features/paciente/dashboard').then((m) => m.PacienteDashboardPage) },
      { path: 'expediente', title: 'Mi expediente', loadComponent: () => import('./features/paciente/expediente').then((m) => m.ExpedientePage) },
      { path: 'asistente', title: 'Asistente', loadComponent: () => import('./features/paciente/asistente').then((m) => m.AsistentePage) },
      { path: 'resultados', title: 'Resultados y seguimiento', loadComponent: () => import('./features/paciente/resultados').then((m) => m.ResultadosPage) },
      { path: 'resultados/:id', title: 'Resultado', loadComponent: () => import('./features/paciente/resultado-detalle').then((m) => m.ResultadoDetallePage) },
    ],
  },

  // ---------------- Médico ----------------
  {
    path: 'medico',
    loadComponent: () => import('./shared/shell').then((m) => m.Shell),
    canActivate: [soloRol('MEDICO')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
      { path: 'inicio', title: 'Inicio', loadComponent: () => import('./features/medico/dashboard').then((m) => m.MedicoDashboardPage) },
      { path: 'citas', title: 'Citas de hoy', loadComponent: () => import('./features/medico/citas').then((m) => m.CitasPage) },
      { path: 'evaluaciones', title: 'Evaluaciones IA', loadComponent: () => import('./features/medico/evaluaciones').then((m) => m.EvaluacionesPage) },
      { path: 'evaluaciones/:id', title: 'Evaluación', loadComponent: () => import('./features/medico/evaluacion-detalle').then((m) => m.EvaluacionDetallePage) },
      { path: 'pacientes', title: 'Pacientes', loadComponent: () => import('./features/medico/pacientes').then((m) => m.PacientesPage) },
      { path: 'pacientes/:id', title: 'Seguimiento del paciente', loadComponent: () => import('./features/medico/paciente-detalle').then((m) => m.PacienteDetallePage) },
    ],
  },

  // ---------------- Jefe de departamento ----------------
  {
    path: 'jefe',
    loadComponent: () => import('./shared/shell').then((m) => m.Shell),
    canActivate: [soloRol('ADMIN')],
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'medicos' },
      { path: 'medicos', title: 'Médicos', loadComponent: () => import('./features/admin/medicos').then((m) => m.MedicosPage) },
      { path: 'bitacora', title: 'Bitácora de médicos', loadComponent: () => import('./features/admin/bitacora').then((m) => m.BitacoraPage) },
    ],
  },

  { path: '**', redirectTo: 'login' },
];
