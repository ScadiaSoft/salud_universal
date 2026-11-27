import { HttpClient, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, tap, throwError } from 'rxjs';
import { API } from './api';
import { AuthResponse, RegistroPaciente, Rol, Usuario } from './models';

const CLAVE = 'su.sesion';

interface SesionGuardada {
  token: string;
  usuario: Usuario;
  expira: number; // epoch ms
}

export const INICIO_POR_ROL: Record<Rol, string> = {
  PACIENTE: '/paciente',
  MEDICO: '/medico',
  ADMIN: '/jefe',
};

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);
  private sesion = signal<SesionGuardada | null>(this.leer());

  readonly usuario = computed(() => this.sesion()?.usuario ?? null);
  readonly autenticado = computed(() => this.sesion() !== null);

  get token(): string | null {
    return this.sesion()?.token ?? null;
  }

  login(correo: string, password: string) {
    return this.http.post<AuthResponse>(`${API}/auth/login`, { correo, password }).pipe(tap((r) => this.guardar(r)));
  }

  registrar(datos: RegistroPaciente) {
    return this.http.post<AuthResponse>(`${API}/auth/registro`, datos).pipe(tap((r) => this.guardar(r)));
  }

  cerrarSesion(redirigir = true) {
    localStorage.removeItem(CLAVE);
    this.sesion.set(null);
    if (redirigir) this.router.navigateByUrl('/login');
  }

  rutaInicio(): string {
    const u = this.usuario();
    return u ? INICIO_POR_ROL[u.rol] : '/login';
  }

  private guardar(r: AuthResponse) {
    const s: SesionGuardada = { token: r.token, usuario: r.usuario, expira: expiracion(r.token) };
    localStorage.setItem(CLAVE, JSON.stringify(s));
    this.sesion.set(s);
  }

  private leer(): SesionGuardada | null {
    try {
      const s = JSON.parse(localStorage.getItem(CLAVE) ?? 'null') as SesionGuardada | null;
      return s && s.expira > Date.now() ? s : null;
    } catch {
      return null;
    }
  }
}

function expiracion(token: string): number {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return payload.exp * 1000;
  } catch {
    return Date.now() + 60 * 60 * 1000;
  }
}

/** Agrega el JWT y cierra la sesión si el servidor responde 401. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token;
  const peticion = token && req.url.startsWith(API) ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
  return next(peticion).pipe(
    catchError((err: HttpErrorResponse) => {
      if (err.status === 401 && token) auth.cerrarSesion();
      return throwError(() => err);
    }),
  );
};

/** Permite la ruta solo al rol indicado; si no, manda a login o al inicio de su rol. */
export function soloRol(rol: Rol): CanActivateFn {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);
    const u = auth.usuario();
    if (!u) return router.parseUrl('/login');
    return u.rol === rol ? true : router.parseUrl(INICIO_POR_ROL[u.rol]);
  };
}

/** Para /login: si ya hay sesión, ir directo al inicio del rol. */
export const invitado: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.autenticado() ? inject(Router).parseUrl(auth.rutaInicio()) : true;
};

/** Mensaje legible de un error HTTP (ProblemDetail.detail del backend). */
export function mensajeError(err: unknown, porDefecto = 'Ocurrió un error. Intenta de nuevo.'): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return 'No hay conexión con el servidor.';
    const detalle = (err.error as { detail?: string } | null)?.detail;
    if (detalle) return detalle;
  }
  return porDefecto;
}
