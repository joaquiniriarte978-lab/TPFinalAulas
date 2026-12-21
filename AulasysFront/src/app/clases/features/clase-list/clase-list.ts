import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { ClaseClient } from '../../data-access/clase-client';
import { MateriaClient } from '../../../materias/data-access/materia-client';
import { AulaClient } from '../../../aulas/data-access/aula-client';
import { Clase, ORIGEN_CLASE } from '../../data-access/clase';
import { AuthService } from '../../../auth/data-access/auth.service';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

const DIAS = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];

function aIso(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function inicioSemana(fecha: string): string {
  const d = new Date(`${fecha}T12:00:00`);
  const dia = d.getDay();
  d.setDate(d.getDate() - (dia === 0 ? 6 : dia - 1));
  return aIso(d);
}

function sumarDias(fecha: string, dias: number): string {
  const d = new Date(`${fecha}T12:00:00`);
  d.setDate(d.getDate() + dias);
  return aIso(d);
}

@Component({
  imports: [],
  selector: 'app-clase-list',
  styleUrl: './clase-list.css',
  templateUrl: './clase-list.html',
})
export default class ClaseList implements OnInit {
  private readonly client = inject(ClaseClient);
  private readonly materiaClient = inject(MateriaClient);
  private readonly aulaClient = inject(AulaClient);
  private readonly router = inject(Router);
  protected readonly origenClase = ORIGEN_CLASE;
  protected readonly auth = inject(AuthService);
  private readonly notifications = inject(NotificationService);

  protected readonly esAlumno = computed(() => this.auth.user()?.rol === 'ALUMNO');

  protected readonly materias = toSignal(this.materiaClient.getAllMaterias(), {
    initialValue: [],
  });
  protected readonly aulas = toSignal(this.aulaClient.getAllAulas(), {
    initialValue: [],
  });

  protected readonly clases = signal<Clase[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');
  protected readonly detail = signal<Clase | null>(null);
  protected readonly actualizandoFavorita = signal<number | null>(null);

  protected readonly initialValues = {
    fecha: new Date().toLocaleDateString('en-CA'),
    materia: '',
    aula: '',
  };

  protected readonly fecha = signal(this.initialValues.fecha);
  protected readonly materia = signal(this.initialValues.materia);
  protected readonly aula = signal(this.initialValues.aula);
  protected readonly soloFavoritas = signal(false);
  protected readonly vista = signal<'lista' | 'semana'>('lista');

  protected readonly semanaDesde = computed(() =>
    inicioSemana(this.fecha() || new Date().toLocaleDateString('en-CA')),
  );

  protected readonly dias = computed(() =>
    DIAS.map((nombre, i) => {
      const f = sumarDias(this.semanaDesde(), i);
      return { nombre, fecha: f, corta: `${f.slice(8, 10)}/${f.slice(5, 7)}` };
    }),
  );

  protected readonly franjas = computed(() =>
    [...new Set(this.clases().map((c) => this.franjaDe(c)))].sort(),
  );

  ngOnInit() {
    this.buscar();
  }

  franjaDe(c: Clase) {
    return `${c.horaInicio.slice(0, 5)}–${c.horaFin.slice(0, 5)}`;
  }

  celda(fechaDia: string, franja: string): Clase[] {
    return this.clases().filter((c) => c.fecha === fechaDia && this.franjaDe(c) === franja);
  }

  delDia(fechaDia: string): Clase[] {
    return this.clases().filter((c) => c.fecha === fechaDia);
  }

  cambiarVista(nuevaVista: 'lista' | 'semana') {
    if (this.vista() === nuevaVista) return;
    this.vista.set(nuevaVista);
    this.buscar();
  }

  moverSemana(semanas: number) {
    this.fecha.set(sumarDias(this.semanaDesde(), semanas * 7));
    this.buscar();
  }

  toggleSoloFavoritas() {
    this.soloFavoritas.update((actual) => !actual);
    this.buscar();
  }

  toggleFavorita(clase: Clase) {
    if (clase.comisionId === null || this.actualizandoFavorita() === clase.comisionId) return;
    const nuevoEstado = !clase.favorita;
    this.actualizandoFavorita.set(clase.comisionId);
    this.error.set('');

    const request$ = nuevoEstado
      ? this.client.marcarFavorita(clase.comisionId)
      : this.client.quitarFavorita(clase.comisionId);

    request$.subscribe({
      next: () => {
        this.clases.update((lista) => {
          const actualizada = lista.map((item) =>
            item.comisionId === clase.comisionId ? { ...item, favorita: nuevoEstado } : item,
          );
          return this.soloFavoritas() && !nuevoEstado
            ? actualizada.filter((item) => item.comisionId !== clase.comisionId)
            : actualizada;
        });
        this.detail.update((actual) =>
          actual && actual.comisionId === clase.comisionId
            ? { ...actual, favorita: nuevoEstado }
            : actual,
        );
        this.actualizandoFavorita.set(null);
        this.notifications.show(
          nuevoEstado ? 'Clase agregada a favoritas.' : 'Clase quitada de favoritas.',
        );
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.actualizandoFavorita.set(null);
      },
    });
  }

  buscar() {
    if (!this.fecha()) return;
    this.loading.set(true);
    this.error.set('');
    this.detail.set(null);

    const filtrarFavoritas = this.esAlumno() && this.soloFavoritas();
    const request$ =
      this.vista() === 'semana'
        ? this.client.getSemana(
            this.semanaDesde(),
            this.materia(),
            this.aula(),
            filtrarFavoritas,
          )
        : this.client.getClases(this.fecha(), this.materia(), this.aula(), filtrarFavoritas);

    request$.subscribe({
      next: (data) => {
        this.clases.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
  }

  limpiarFiltros() {
    this.fecha.set(this.initialValues.fecha);
    this.materia.set(this.initialValues.materia);
    this.aula.set(this.initialValues.aula);
    this.soloFavoritas.set(false);
    this.buscar();
  }

  tieneUbicacionEnPlano(clase: Clase): boolean {
    return !!this.aulas().find((a) => a.id === clase.aulaId)?.codigoPlano;
  }

  verEnPlano(clase: Clase) {
    this.router.navigate(ROUTE_COMMANDS.plano, {
      queryParams: {
        aula: clase.aulaId,
        fecha: clase.fecha,
        inicio: clase.horaInicio.slice(0, 5),
      },
    });
  }
}
