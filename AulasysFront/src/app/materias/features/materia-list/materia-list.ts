import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { MateriaClient } from '../../data-access/materia-client';
import { ComisionClient } from '../../../comisiones/data-access/comision-client';
import { ClaseClient } from '../../../clases/data-access/clase-client';
import { AuthService } from '../../../auth/data-access/auth.service';
import { Materia } from '../../data-access/materia';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { ConfirmationService } from '../../../shared/confirmation.service';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

@Component({
  imports: [],
  selector: 'app-materia-list',
  styleUrl: './materia-list.css',
  templateUrl: './materia-list.html',
})
export default class MateriaList implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly client = inject(MateriaClient);
  private readonly comisionClient = inject(ComisionClient);
  private readonly claseClient = inject(ClaseClient);
  private readonly router = inject(Router);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly notificationService = inject(NotificationService);

  protected readonly esAlumno = computed(() => this.auth.user()?.rol === 'ALUMNO');

  protected readonly materias = signal<Materia[]>([]);
  protected readonly materiasFavoritasIds = signal<Set<number>>(new Set());
  protected readonly soloFavoritas = signal(false);
  protected readonly loading = signal(false);
  protected readonly error = signal('');

  protected readonly query = signal('');
  protected readonly laboratorio = signal('');

  protected readonly filtered = computed(() =>
    this.materias().filter(
      (m) =>
        m.nombre.toLowerCase().includes(this.query().toLowerCase()) &&
        (!this.laboratorio() || String(m.requiereLaboratorio) === this.laboratorio()) &&
        (!this.soloFavoritas() || this.materiasFavoritasIds().has(m.id)),
    ),
  );

  ngOnInit() {
    this.load();
  }

  toggleSoloFavoritas() {
    this.soloFavoritas.update((actual) => !actual);
  }

  load() {
    this.loading.set(true);
    this.error.set('');

    if (this.esAlumno()) {
      forkJoin({
        materias: this.client.getAllMaterias(),
        comisiones: this.comisionClient.getAllComisiones(),
        favoritas: this.claseClient.getFavoritas(),
      }).subscribe({
        next: ({ materias, comisiones, favoritas }) => {
          const favoritasSet = new Set(favoritas);
          const materiasConFavorita = new Set(
            comisiones.filter((c) => favoritasSet.has(c.id)).map((c) => c.id_materia),
          );
          this.materias.set(materias);
          this.materiasFavoritasIds.set(materiasConFavorita);
          this.loading.set(false);
        },
        error: (err) => {
          this.error.set(mensajeError(err));
          this.loading.set(false);
        },
      });
      return;
    }

    this.client.getAllMaterias().subscribe({
      next: (data) => {
        this.materias.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
  }

  clear() {
    this.query.set('');
    this.laboratorio.set('');
    this.soloFavoritas.set(false);
  }

  irANueva() {
    this.router.navigate(ROUTE_COMMANDS.nuevaMateria);
  }

  irAEditar(materia: Materia) {
    this.router.navigate(ROUTE_COMMANDS.editarMateria(materia.id));
  }

  async eliminar(materia: Materia) {
    const confirmed = await this.confirmationService.requestConfirmation(
      `¿Seguro que deseás eliminar la materia "${materia.nombre}"?`,
    );
    if (!confirmed) return;

    this.client.deleteMateria(materia.id).subscribe({
      next: () => {
        this.notificationService.show('Materia eliminada correctamente.');
        this.load();
      },
      error: (err) => this.error.set(mensajeError(err)),
    });
  }
}
