import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ComisionClient } from '../../data-access/comision-client';
import { ClaseClient } from '../../../clases/data-access/clase-client';
import { AuthService } from '../../../auth/data-access/auth.service';
import { ClaseFija, Comision } from '../../data-access/comision';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { ConfirmationService } from '../../../shared/confirmation.service';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';
import ComisionForm from '../comision-form/comision-form';
import ClaseFijaForm from '../clase-fija-form/clase-fija-form';

@Component({
  imports: [ComisionForm, ClaseFijaForm],
  selector: 'app-comision-detail',
  styleUrl: './comision-detail.css',
  templateUrl: './comision-detail.html',
})
export default class ComisionDetail implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly client = inject(ComisionClient);
  private readonly claseClient = inject(ClaseClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly notificationService = inject(NotificationService);

  protected readonly esAlumno = computed(() => this.auth.user()?.rol === 'ALUMNO');
  protected readonly id = this.route.snapshot.paramMap.get('id');
  protected readonly comision = signal<Comision | null>(null);
  protected readonly clasesFijas = computed(() => this.comision()?.clasesFijas ?? []);
  protected readonly puedeAgregarClase = computed(() => {
    const c = this.comision();
    return !!c && this.clasesFijas().length < c.tomosSemanales;
  });
  protected readonly editingClase = signal<ClaseFija | null>(null);
  protected readonly favorita = signal(false);
  protected readonly actualizandoFavorita = signal(false);
  protected readonly mode = signal<'view' | 'edit' | 'clase'>('view');
  protected readonly error = signal('');

  ngOnInit() {
    this.load();
  }

  load() {
    if (!this.id) return;
    this.error.set('');
    if (this.esAlumno()) {
      forkJoin({
        comision: this.client.getComisionById(this.id),
        favoritas: this.claseClient.getFavoritas(),
      }).subscribe({
        next: ({ comision, favoritas }) => {
          this.comision.set(comision);
          this.favorita.set(favoritas.includes(comision.id));
        },
        error: (err) => this.error.set(mensajeError(err)),
      });
      return;
    }

    this.client.getComisionById(this.id).subscribe({
      next: (c) => this.comision.set(c),
      error: (err) => this.error.set(mensajeError(err)),
    });
  }

  toggleFavorita(c: Comision) {
    if (this.actualizandoFavorita()) return;
    const nuevoEstado = !this.favorita();
    this.actualizandoFavorita.set(true);
    this.error.set('');

    const request$ = nuevoEstado
      ? this.claseClient.marcarFavorita(c.id)
      : this.claseClient.quitarFavorita(c.id);

    request$.subscribe({
      next: () => {
        this.favorita.set(nuevoEstado);
        this.actualizandoFavorita.set(false);
        this.notificationService.show(
          nuevoEstado ? 'Comisión agregada a favoritas.' : 'Comisión quitada de favoritas.',
        );
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.actualizandoFavorita.set(false);
      },
    });
  }

  agregarClaseFija() {
    this.editingClase.set(null);
    this.mode.set('clase');
  }

  editarClaseFija(f: ClaseFija) {
    this.editingClase.set(f);
    this.mode.set('clase');
  }

  cancelarEdicion() {
    this.editingClase.set(null);
    this.mode.set('view');
  }

  onSaved() {
    this.editingClase.set(null);
    this.mode.set('view');
    this.load();
  }

  async quitarClaseFija(f: ClaseFija) {
    const confirmed = await this.confirmationService.requestConfirmation(
      `¿Seguro que deseás quitar la clase del ${f.diaSemana} (${f.horaInicio.slice(0, 5)}–${f.horaFin.slice(0, 5)}) en ${f.aulaNombre}?`,
    );
    if (!confirmed) return;

    this.client.deleteClaseFija(f.id).subscribe({
      next: () => {
        this.notificationService.show('Clase fija quitada.');
        this.load();
      },
      error: (err) => this.error.set(mensajeError(err)),
    });
  }

  
  async eliminarComision(c: Comision) {
    const confirmed = await this.confirmationService.requestConfirmation(
      `¿Seguro que deseás eliminar la comisión #${c.id} de ${c.materiaNombre}?`,
    );
    if (!confirmed) return;

    this.borrarComision(c.id, false);
  }

  private borrarComision(id: number, forzar: boolean) {
    this.client.deleteComision(id, forzar).subscribe({
      next: () => {
        this.notificationService.show('Comisión eliminada.');
        this.router.navigate(ROUTE_COMMANDS.comisiones);
      },
      error: async (err) => {
        const msg = mensajeError(err);
        if (msg.startsWith('CONFIRMACION_BORRAR_COMISION:')) {
          const texto = msg.slice('CONFIRMACION_BORRAR_COMISION:'.length).trim();
          const confirmed = await this.confirmationService.requestConfirmation(texto);
          if (confirmed) {
            this.borrarComision(id, true);
          }
        } else {
          this.error.set(msg);
        }
      },
    });
  }

  volver() {
    this.router.navigate(ROUTE_COMMANDS.comisiones);
  }
}
