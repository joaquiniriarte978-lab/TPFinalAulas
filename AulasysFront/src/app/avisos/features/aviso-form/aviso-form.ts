import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { FormField, FormRoot, form, maxLength, validate } from '@angular/forms/signals';
import { AvisoClient } from '../../data-access/aviso-client';
import { Aviso, ELEMENTOS, ElementoAfectado } from '../../data-access/aviso';
import { Mesa } from '../../../aulas/data-access/mesa';
import { MapaMesas } from '../../../aulas/features/mapa-mesas/mapa-mesas';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { FieldError } from '../../../shared/field-error/field-error';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

/**
 * Alta y edición de avisos.
 * HU-31: al crear un aviso, el profesor elige el aula, después la mesa afectada en el mapa
 * (o ninguna si es un problema general del aula) y, en laboratorios, si falla la computadora.
 */
@Component({
  imports: [FormRoot, FormField, FieldError, MapaMesas],
  selector: 'app-aviso-form',
  styleUrl: './aviso-form.css',
  templateUrl: './aviso-form.html',
})
export default class AvisoForm implements OnInit {
  private readonly client = inject(AvisoClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);

  protected readonly id = this.route.snapshot.paramMap.get('id');
  // Solo las aulas donde el profesor tiene o tuvo clase (regla de negocio de los avisos).
  protected readonly aulas = toSignal(this.client.getAulasHabilitadas(), { initialValue: [] });
  protected readonly error = signal('');
  protected readonly submitting = signal(false);

  // Al editar se muestra el aviso original: el aula y la mesa ya no se pueden cambiar.
  protected readonly avisoOriginal = signal<Aviso | null>(null);

  // Mesa elegida en el mapa. null = problema general del aula.
  protected readonly mesa = signal<Mesa | null>(null);
  protected readonly elemento = signal<ElementoAfectado>('MESA');
  protected readonly elementos = ELEMENTOS;

  protected readonly formModel = signal({ id_aula: '', mensaje: '' });

  protected readonly idAulaElegida = computed(() => Number(this.formModel().id_aula) || null);

  protected readonly ubicacion = computed(() => {
    if (!this.idAulaElegida()) return 'Primero elegí un aula.';
    const mesa = this.mesa();
    return mesa ? `Mesa ${mesa.numero}` : 'Problema general del aula';
  });

  protected readonly avisoForm = form(
    this.formModel,
    (path) => {
      validate(path.id_aula, ({ value }) =>
        Number(value()) > 0 ? undefined : { kind: 'required', message: 'Seleccioná un aula.' },
      );
      validate(path.mensaje, ({ value }) =>
        value().trim() ? undefined : { kind: 'required', message: 'Completá este campo.' },
      );
      maxLength(path.mensaje, 255, { message: 'Máximo 255 caracteres.' });
    },
    {
      submission: {
        action: async () => {
          if (this.submitting()) return;
          this.submitting.set(true);
          this.error.set('');
          const mensaje = this.formModel().mensaje.trim();

          const request$ = this.id
            ? this.client.editAviso({ mensaje }, this.id)
            : this.client.addAviso({
                id_aula: Number(this.formModel().id_aula),
                id_mesa: this.mesa()?.id ?? null,
                elementoAfectado: this.elementoAfectado(),
                mensaje,
              });

          request$.subscribe({
            next: () => {
              this.submitting.set(false);
              this.notificationService.show('Aviso guardado.');
              this.router.navigate(ROUTE_COMMANDS.avisos);
            },
            error: (err) => {
              this.submitting.set(false);
              this.error.set(mensajeError(err));
            },
          });
        },
      },
    },
  );

  ngOnInit() {
    if (this.id) {
      this.client.getAvisoById(this.id).subscribe({
        next: (aviso) => {
          this.avisoOriginal.set(aviso);
          this.formModel.set({ id_aula: String(aviso.idAula), mensaje: aviso.mensaje });
        },
        error: (err) => this.error.set(mensajeError(err)),
      });
    }
  }

  /** Al cambiar de aula, la mesa elegida deja de valer. */
  cambiarAula() {
    this.mesa.set(null);
    this.elemento.set('MESA');
  }

  /** Sin mesa no hay elemento; en mesas sin computadora el problema es siempre de la mesa. */
  private elementoAfectado(): ElementoAfectado | null {
    const mesa = this.mesa();
    if (!mesa) return null;
    return mesa.tieneComputadora ? this.elemento() : 'MESA';
  }

  cancelar() {
    this.router.navigate(ROUTE_COMMANDS.avisos);
  }
}
