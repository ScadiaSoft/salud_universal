import { DatePipe } from '@angular/common';
import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { PacienteApi } from '../../core/api';
import { Mensaje } from '../../core/models';
import { Notificador } from '../../shared/notificador';

/** Chatbot de pre-evaluación. Al finalizar, la evaluación pasa a la bandeja de los médicos. */
@Component({
  selector: 'app-asistente',
  imports: [
    DatePipe, FormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule,
    MatProgressSpinnerModule, MatTooltipModule,
  ],
  templateUrl: './asistente.html',
})
export class AsistentePage {
  private api = inject(PacienteApi);
  private router = inject(Router);
  private notificar = inject(Notificador);
  private contenedor = viewChild<ElementRef<HTMLElement>>('contenedorMensajes');

  readonly evaluacionId = signal<number | null>(null);
  readonly mensajes = signal<Mensaje[]>([]);
  readonly alarmas = signal<Set<number>>(new Set());
  readonly alarmaActiva = signal(false);
  readonly puedeFinalizar = signal(false);
  readonly cargando = signal(true);
  readonly escribiendo = signal(false);
  readonly finalizando = signal(false);
  texto = '';

  readonly sugerencias = ['Tengo dolor de cabeza', 'Tengo fiebre y tos', 'Me duele el estómago', 'Tengo una erupción en la piel'];

  constructor() {
    this.api.chatActivo().subscribe({
      next: (chat) => {
        if (chat) {
          this.cargarChat(chat.evaluacionId, chat.mensajes, chat.puedeFinalizar, chat.alarmaActivada);
        }
        this.cargando.set(false);
      },
      error: (e) => {
        this.cargando.set(false);
        this.notificar.error(e);
      },
    });
  }

  iniciar() {
    this.cargando.set(true);
    this.api.iniciarChat().subscribe({
      next: (c) => {
        this.cargarChat(c.evaluacionId, c.mensajes, c.puedeFinalizar, c.alarmaActivada);
        this.cargando.set(false);
      },
      error: (e) => {
        this.cargando.set(false);
        this.notificar.error(e);
      },
    });
  }

  enviar(contenido = this.texto) {
    const id = this.evaluacionId();
    const t = contenido.trim();
    if (!id || !t || this.escribiendo()) return;
    this.texto = '';
    const temporal: Mensaje = { id: -Date.now(), autor: 'PACIENTE', contenido: t, creadoEn: new Date().toISOString() };
    this.mensajes.update((m) => [...m, temporal]);
    this.escribiendo.set(true);
    this.bajar();

    this.api.enviarMensaje(id, t).subscribe({
      next: (r) => {
        this.mensajes.update((m) => [...m.filter((x) => x.id !== temporal.id), r.mensajePaciente, r.respuesta]);
        if (r.alarma) {
          this.alarmas.update((s) => new Set(s).add(r.respuesta.id));
          this.alarmaActiva.set(true);
        }
        this.puedeFinalizar.set(r.puedeFinalizar);
        this.escribiendo.set(false);
        this.bajar();
      },
      error: (e) => {
        this.mensajes.update((m) => m.filter((x) => x.id !== temporal.id));
        this.texto = t;
        this.escribiendo.set(false);
        this.notificar.error(e, 'No se pudo enviar el mensaje.');
      },
    });
  }

  alPresionarTecla(ev: KeyboardEvent) {
    if (ev.key === 'Enter' && !ev.shiftKey) {
      ev.preventDefault();
      this.enviar();
    }
  }

  finalizar() {
    const id = this.evaluacionId();
    if (!id) return;
    this.finalizando.set(true);
    this.api.finalizarChat(id).subscribe({
      next: (e) => {
        this.notificar.ok('Tu evaluación fue enviada a revisión médica');
        this.router.navigate(['/paciente/resultados', e.id]);
      },
      error: (e) => {
        this.finalizando.set(false);
        this.notificar.error(e);
      },
    });
  }

  private cargarChat(id: number, mensajes: Mensaje[], puedeFinalizar: boolean, alarma: boolean) {
    this.evaluacionId.set(id);
    this.mensajes.set(mensajes);
    this.puedeFinalizar.set(puedeFinalizar);
    this.alarmaActiva.set(alarma);
    this.bajar();
  }

  private bajar() {
    setTimeout(() => {
      const el = this.contenedor()?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
