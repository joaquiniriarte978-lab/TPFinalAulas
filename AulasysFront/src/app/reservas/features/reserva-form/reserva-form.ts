import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import {
  disabled,
  FormField,
  FormRoot,
  form,
  required,
  validate,
} from '@angular/forms/signals';
import { ReservaClient } from '../../data-access/reserva-client';
import { AulaClient } from '../../../aulas/data-access/aula-client';
import { MateriaClient } from '../../../materias/data-access/materia-client';
import { ComisionClient } from '../../../comisiones/data-access/comision-client';
import {
  BLOQUES,
  BloqueHorario,
  bloquesPorTurno,
  buscarBloquePorHoras,
} from '../../../comisiones/data-access/comision';
import { AuthService } from '../../../auth/data-access/auth.service';
import { Reserva } from '../../data-access/reserva';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { FieldError } from '../../../shared/field-error/field-error';
import { ConfirmationService } from '../../../shared/confirmation.service';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

@Component({
  imports: [FormRoot, FormField, FieldError],
  selector: 'app-reserva-form',
  styleUrl: './reserva-form.css',
  templateUrl: './reserva-form.html',
})
export default class ReservaForm {
  protected readonly auth = inject(AuthService);
  private readonly client = inject(ReservaClient);
  private readonly aulaClient = inject(AulaClient);
  private readonly comisionClient = inject(ComisionClient);
  private readonly router = inject(Router);
  private readonly parametros = inject(ActivatedRoute).snapshot.queryParamMap;
  private readonly materiaClient = inject(MateriaClient);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly notificationService = inject(NotificationService);

  readonly editingReserva = input<Reserva>();
  readonly saved = output<Reserva>();
  readonly cancelled = output<void>();

  protected readonly error = signal('');
  protected readonly submitting = signal(false);

  protected readonly aulas = toSignal(this.aulaClient.getAllAulas(), { initialValue: [] });
  private readonly materias = toSignal(this.materiaClient.getAllMaterias(), { initialValue: [] });
  protected readonly materiasTutoria = computed(() =>
    this.materias().filter((m) =>
      this.auth.isAdmin()
        ? m.id === this.editingReserva()?.id_materia_tutoria
        : this.auth.user()?.materiasIds?.includes(m.id),
    ),
  );
  protected readonly comisiones = toSignal(
    this.auth.isAdmin()
      ? this.comisionClient.getAllComisiones()
      : this.comisionClient.getMisComisiones(),
    { initialValue: [] },
  );

  protected readonly formModel = linkedSignal(() => {
    const r = this.editingReserva();
    const tutoria = r
      ? r.id_comision === null
      : !this.auth.isAdmin() && this.parametros.get('tipo') === 'tutoria';
    const bloque = r
      ? buscarBloquePorHoras(r.horaInicio, r.horaFin)
      : BLOQUES.find((b) => b.codigo === this.parametros.get('bloque'));
    return {
      tipo: tutoria ? 'tutoria' : 'comision',
      id_comision: String(r?.id_comision ?? ''),
      id_materia_tutoria: String(r?.id_materia_tutoria ?? ''),
      id_aula: String(r?.id_aula ?? this.parametros.get('aula') ?? ''),
      fecha: r?.fecha ?? this.parametros.get('fecha') ?? new Date().toLocaleDateString('en-CA'),
      bloqueHorario: (bloque?.codigo ?? '') as BloqueHorario | '',
    };
  });

  protected readonly esTutoria = computed(() => this.formModel().tipo === 'tutoria');

  protected readonly comisionSeleccionada = computed(() =>
    this.comisiones().find((c) => c.id === Number(this.formModel().id_comision)),
  );

  protected readonly bloques = computed(() => {
    if (this.esTutoria()) return BLOQUES;
    const comision = this.comisionSeleccionada();
    return comision ? bloquesPorTurno(comision.horario) : [];
  });

  protected readonly reservaForm = form(
    this.formModel,
    (path) => {
      disabled(path.id_comision, () => this.esTutoria());
      disabled(path.id_materia_tutoria, () => !this.esTutoria());
      required(path.id_materia_tutoria, { message: 'Seleccioná una materia.' });
      validate(path.id_comision, ({ value }) =>
        Number(value()) > 0 ? undefined : { kind: 'required', message: 'Seleccioná una comisión.' },
      );
      validate(path.id_aula, ({ value }) =>
        Number(value()) > 0 ? undefined : { kind: 'required', message: 'Seleccioná un aula.' },
      );
      required(path.fecha, { message: 'Completá este campo.' });
      required(path.bloqueHorario, { message: 'Seleccioná un bloque horario.' });
      disabled(path.bloqueHorario, () => !this.bloques().length);
    },
    {
      submission: {
        action: async () => {
          this.enviar(false);
        },
      },
    },
  );

  onComisionChange() {
    const bloqueActual = this.formModel().bloqueHorario;
    if (bloqueActual && !this.bloques().some((b) => b.codigo === bloqueActual)) {
      this.formModel.update((value) => ({ ...value, bloqueHorario: '' }));
    }
  }

  enviar(liberar: boolean, mantener = false) {
    if (this.submitting()) return;
    this.error.set('');
    const raw = this.formModel();
    const bloque = BLOQUES.find((b) => b.codigo === raw.bloqueHorario);
    if (!bloque) {
      this.error.set('Seleccioná un bloque horario válido.');
      return;
    }

    this.submitting.set(true);
    const payload = {
      id_comision: this.esTutoria() ? null : Number(raw.id_comision),
      id_materia_tutoria: this.esTutoria() ? Number(raw.id_materia_tutoria) : null,
      id_aula: Number(raw.id_aula),
      fecha: raw.fecha,
      horaInicio: bloque.horaInicio,
      horaFin: bloque.horaFin,
      liberarClaseFija: liberar,
      mantenerClaseFija: mantener,
    };

    const current = this.editingReserva();
    const request$ = current
      ? this.client.editReserva(payload, current.id)
      : this.client.addReserva(payload);

    request$.subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.notificationService.show('Reserva guardada.');
        if (current) {
          this.saved.emit(res);
        } else {
          this.router.navigate(ROUTE_COMMANDS.reservas);
        }
      },
      error: async (err) => {
        this.submitting.set(false);
        const msg = mensajeError(err);
        if (msg.startsWith('CONFIRMACION_LIBERAR_AULA:')) {
          const texto = msg.slice('CONFIRMACION_LIBERAR_AULA:'.length).trim();
          const respuesta = await this.confirmationService.requestConfirmation(
            texto,
            'Mantener ambas aulas',
          );
          if (respuesta === true) {
            this.enviar(true);
          } else if (respuesta === 'extra') {
            this.enviar(false, true);
          }

        } else {
          this.error.set(msg);
        }
      },
    });
  }

  cancelar() {
    if (this.editingReserva()) {
      this.cancelled.emit();
    } else {
      this.router.navigate(ROUTE_COMMANDS.reservas);
    }
  }
}
