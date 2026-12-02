import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ComisionClient } from '../../data-access/comision-client';
import { ClaseClient } from '../../../clases/data-access/clase-client';
import { AuthService } from '../../../auth/data-access/auth.service';
import { NotificationService } from '../../../shared/notification.service';
import { Comision } from '../../data-access/comision';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { mensajeError } from '../../../shared/error-message';

@Component({
  imports: [],
  selector: 'app-comision-list',
  styleUrl: './comision-list.css',
  templateUrl: './comision-list.html',
})
export default class ComisionList implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly client = inject(ComisionClient);
  private readonly claseClient = inject(ClaseClient);
  private readonly notificationService = inject(NotificationService);
  private readonly router = inject(Router);

  protected readonly esAlumno = computed(() => this.auth.user()?.rol === 'ALUMNO');
  protected readonly esProfesor = computed(() => this.auth.user()?.rol === 'PROFESOR');

  protected readonly comisiones = signal<Comision[]>([]);
  protected readonly favoritasIds = signal<Set<number>>(new Set());
  protected readonly soloFavoritas = signal(false);
  protected readonly actualizandoFavorita = signal<number | null>(null);
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly query = signal('');

  protected readonly filtered = computed(() =>
    this.comisiones().filter(
      (c) =>
        `${c.materiaNombre} ${c.profesorNombre} ${c.id}`
          .toLowerCase()
          .includes(this.query().toLowerCase()) &&
        (!this.soloFavoritas() || this.favoritasIds().has(c.id)),
    ),
  );

  ngOnInit() {
    this.load();
  }

  esFavorita(id: number) {
    return this.favoritasIds().has(id);
  }

  toggleSoloFavoritas() {
    this.soloFavoritas.update((actual) => !actual);
  }

  toggleFavorita(comision: Comision) {
    if (this.actualizandoFavorita() === comision.id) return;
    const nuevoEstado = !this.esFavorita(comision.id);
    this.actualizandoFavorita.set(comision.id);
    this.error.set('');

    const request$ = nuevoEstado
      ? this.claseClient.marcarFavorita(comision.id)
      : this.claseClient.quitarFavorita(comision.id);

    request$.subscribe({
      next: () => {
        this.favoritasIds.update((actual) => {
          const siguiente = new Set(actual);
          if (nuevoEstado) {
            siguiente.add(comision.id);
          } else {
            siguiente.delete(comision.id);
          }
          return siguiente;
        });
        this.actualizandoFavorita.set(null);
        this.notificationService.show(
          nuevoEstado ? 'Comisión agregada a favoritas.' : 'Comisión quitada de favoritas.',
        );
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.actualizandoFavorita.set(null);
      },
    });
  }

  load() {
    this.loading.set(true);
    this.error.set('');

    if (this.esAlumno()) {
      forkJoin({
        comisiones: this.client.getAllComisiones(),
        favoritas: this.claseClient.getFavoritas(),
      }).subscribe({
        next: ({ comisiones, favoritas }) => {
          this.comisiones.set(comisiones);
          this.favoritasIds.set(new Set(favoritas));
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(mensajeError(err));
          this.loading.set(false);
        },
      });
      return;
    }

    const request$ = this.esProfesor()
      ? this.client.getMisComisiones()
      : this.client.getAllComisiones();

    request$.subscribe({
      next: (data) => {
        this.comisiones.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
  }

  irANueva() {
    this.router.navigate(ROUTE_COMMANDS.nuevaComision);
  }

  irADetalle(c: Comision) {
    this.router.navigate(ROUTE_COMMANDS.detalleComision(c.id));
  }
}
