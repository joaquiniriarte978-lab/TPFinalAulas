import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormField, FormRoot, form, required, validate } from '@angular/forms/signals';
import { ComisionClient } from '../../data-access/comision-client';
import { AulaClient } from '../../../aulas/data-access/aula-client';
import {
  BloqueHorario,
  bloquesPorTurno,
  ClaseFija,
  Comision,
  DIAS,
  DiaSemana,
} from '../../data-access/comision';
import { FieldError } from '../../../shared/field-error/field-error';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

@Component({
  imports: [FormRoot, FormField, FieldError],
  selector: 'app-clase-fija-form',
  styleUrl: './clase-fija-form.css',
  templateUrl: './clase-fija-form.html',
})
export default class ClaseFijaForm {
  private readonly client = inject(ComisionClient);
  private readonly aulaClient = inject(AulaClient);
  private readonly notificationService = inject(NotificationService);

  readonly comision = input.required<Comision>();
  readonly editingClase = input<ClaseFija | null>(null);
  readonly saved = output<void>();
  readonly cancelled = output<void>();

  protected readonly dias = DIAS;
  protected readonly bloques = computed(() => bloquesPorTurno(this.comision().horario));
  protected readonly error = signal('');
  protected readonly submitting = signal(false);
  protected readonly aulas = toSignal(this.aulaClient.getAllAulas(), { initialValue: [] });

  protected readonly claseModel = linkedSignal(() => {
    const f = this.editingClase();
    const primerBloque = this.bloques()[0].codigo;
    return f
      ? {
          id_aula: String(f.id_aula),
          diaSemana: f.diaSemana,
          bloqueHorario: f.bloqueHorario,
        }
      : {
          id_aula: '',
          diaSemana: 'LUNES' as DiaSemana,
          bloqueHorario: primerBloque as BloqueHorario,
        };
  });

  protected readonly claseForm = form(
    this.claseModel,
    (path) => {
      validate(path.id_aula, ({ value }) =>
        Number(value()) > 0 ? undefined : { kind: 'required', message: 'Seleccioná un aula.' },
      );
      required(path.diaSemana, { message: 'Completá este campo.' });
      required(path.bloqueHorario, { message: 'Seleccioná un bloque horario.' });
    },
    {
      submission: {
        action: async () => {
          if (this.submitting()) return;
          this.error.set('');
          this.submitting.set(true);
          const raw = this.claseModel();
          const actual = this.editingClase();
          const payload = {
            ...(actual ? { id: actual.id } : {}),
            id_comision: this.comision().id,
            id_aula: Number(raw.id_aula),
            diaSemana: raw.diaSemana,
            bloqueHorario: raw.bloqueHorario,
          };

          this.client.addClaseFija(payload).subscribe({
            next: () => {
              this.submitting.set(false);
              this.notificationService.show('Clase fija guardada.');
              this.saved.emit();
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
}
