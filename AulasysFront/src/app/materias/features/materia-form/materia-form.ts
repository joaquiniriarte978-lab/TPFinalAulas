import { Component, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { FormField, FormRoot, form, max, maxLength, min, validate } from '@angular/forms/signals';
import { MateriaClient } from '../../data-access/materia-client';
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
  selector: 'app-materia-form',
  styleUrl: './materia-form.css',
  templateUrl: './materia-form.html',
})
export default class MateriaForm implements OnInit {
  private readonly client = inject(MateriaClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);

  private readonly materias = toSignal(this.client.getAllMaterias(), { initialValue: [] });

  protected readonly id = this.route.snapshot.paramMap.get('id');
  protected readonly error = signal('');
  protected readonly submitting = signal(false);

  protected readonly formModel = signal({
    nombre: '',
    requiereLaboratorio: false,
    tomosSemanales: 2,
  });

  protected readonly materiaForm = form(
    this.formModel,
    (path) => {
      min(path.tomosSemanales, 1, { message: 'Debe tener al menos 1 tomo.' });
      max(path.tomosSemanales, 6, { message: 'No puede tener más de 6 tomos.' });
      validate(path.nombre, ({ value }) =>
        value().trim() ? undefined : { kind: 'required', message: 'Completá este campo.' },
      );
      maxLength(path.nombre, 20, { message: 'Máximo 20 caracteres.' });
      validate(path.nombre, ({ value }) => {
        const ingresado = normalizarNombre(value());
        if (!ingresado) return undefined;
        const idActual = this.id ? Number(this.id) : null;
        const existe = this.materias().some(
          (m) => m.id !== idActual && normalizarNombre(m.nombre) === ingresado,
        );
        return existe
          ? { kind: 'duplicado', message: 'Ya existe una materia con ese nombre.' }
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
          };

          const request$ = this.id
            ? this.client.editMateria(payload, this.id)
            : this.client.addMateria(payload);

          request$.subscribe({
            next: () => {
              this.submitting.set(false);
              this.notificationService.show(
                this.id ? 'Materia actualizada correctamente.' : 'Materia creada correctamente.',
              );
              this.router.navigate(ROUTE_COMMANDS.materias);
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
      this.client.getMateriaById(this.id).subscribe({
        next: (materia) =>
          this.formModel.set({
            nombre: materia.nombre,
            requiereLaboratorio: materia.requiereLaboratorio,
            tomosSemanales: materia.tomosSemanales,
          }),
        error: (err) => this.error.set(mensajeError(err)),
      });
    }
  }

  cancelar() {
    this.router.navigate(ROUTE_COMMANDS.materias);
  }
}
