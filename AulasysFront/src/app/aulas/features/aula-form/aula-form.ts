import { Component, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import {
  FormField,
  FormRoot,
  form,
  max,
  maxLength,
  min,
  required,
  validate,
} from '@angular/forms/signals';
import { AulaClient } from '../../data-access/aula-client';
import { TIPOS_AULA, TipoAula } from '../../data-access/aula';
import { espaciosDePiso } from '../../../plano/data-access/plano-espacios';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { FieldError } from '../../../shared/field-error/field-error';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

function normalizarNombre(nombre: string): string {
  return nombre
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
}

@Component({
  imports: [FormRoot, FormField, FieldError],
  selector: 'app-aula-form',
  styleUrl: './aula-form.css',
  templateUrl: './aula-form.html',
})
export default class AulaForm implements OnInit {
  private readonly client = inject(AulaClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);

  private readonly aulas = toSignal(this.client.getAllAulas(), { initialValue: [] });

  protected readonly id = this.route.snapshot.paramMap.get('id');
  protected readonly tipos = TIPOS_AULA;
  protected readonly espaciosPlantaBaja = espaciosDePiso('PB');
  protected readonly espaciosPrimerPiso = espaciosDePiso('PA');
  protected readonly error = signal('');
  protected readonly submitting = signal(false);

  protected readonly formModel = signal({
    nombre: '',
    capacidad: 30,
    tipo: 'AULA' as TipoAula,
    equipamiento: '',
    codigoPlano: '',
  });

  protected readonly aulaForm = form(
    this.formModel,
    (path) => {
      validate(path.nombre, ({ value }) =>
        value().trim() ? undefined : { kind: 'required', message: 'Completá este campo.' },
      );
      maxLength(path.nombre, 20, { message: 'Máximo 20 caracteres.' });
      validate(path.nombre, ({ value }) => {
        const ingresado = normalizarNombre(value());
        if (!ingresado) return undefined;
        const idActual = this.id ? Number(this.id) : null;
        const existe = this.aulas().some(
          (a) => a.id !== idActual && normalizarNombre(a.nombre) === ingresado,
        );
        return existe
          ? { kind: 'duplicado', message: 'Ya existe un aula con ese nombre.' }
          : undefined;
      });
      min(path.capacidad, 1, { message: 'El valor mínimo es 1.' });
      max(path.capacidad, 100, { message: 'El valor máximo es 100.' });
      validate(path.capacidad, ({ value }) =>
        Number.isInteger(value())
          ? undefined
          : { kind: 'integer', message: 'Ingresá un número entero.' },
      );
      required(path.tipo, { message: 'Completá este campo.' });
      maxLength(path.equipamiento, 255, { message: 'Máximo 255 caracteres.' });
      validate(path.codigoPlano, ({ value }) => {
        const codigo = value().trim();
        if (!codigo) return undefined;
        const ocupada = this.aulaDeEspacio(codigo);
        return ocupada
          ? { kind: 'planoOcupado', message: 'Ese espacio del plano ya está asignado a otra aula.' }
          : undefined;
      });
    },
    {
      submission: {
        action: async () => {
          if (this.submitting()) return;
          this.submitting.set(true);
          this.error.set('');
          const value = this.formModel();
          const payload = {
            ...value,
            nombre: value.nombre.trim(),
            equipamiento: value.equipamiento.trim() || null,
            codigoPlano: value.codigoPlano.trim() || null,
          };

          const request$ = this.id
            ? this.client.editAula(payload, this.id)
            : this.client.addAula(payload);

          request$.subscribe({
            next: () => {
              this.submitting.set(false);
              this.notificationService.show(
                this.id ? 'Aula actualizada correctamente.' : 'Aula creada correctamente.',
              );
              this.router.navigate(ROUTE_COMMANDS.aulas);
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
      this.client.getAulaById(this.id).subscribe({
        next: (aula) =>
          this.formModel.set({
            nombre: aula.nombre,
            capacidad: aula.capacidad,
            tipo: aula.tipo,
            equipamiento: aula.equipamiento ?? '',
            codigoPlano: aula.codigoPlano ?? '',
          }),
        error: (err) => this.error.set(mensajeError(err)),
      });
    }
  }

  aulaDeEspacio(codigoPlano: string) {
    const idActual = this.id ? Number(this.id) : null;
    return this.aulas().find((a) => a.id !== idActual && a.codigoPlano === codigoPlano) ?? null;
  }

  cancelar() {
    this.router.navigate(ROUTE_COMMANDS.aulas);
  }
}
