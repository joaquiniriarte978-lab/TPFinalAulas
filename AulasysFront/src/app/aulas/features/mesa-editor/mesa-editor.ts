import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AulaClient } from '../../data-access/aula-client';
import { MesaClient } from '../../data-access/mesa-client';
import { admiteComputadoras, Aula } from '../../data-access/aula';
import { MAX_COLUMNAS, MAX_FILAS, Mesa, MesaDiseno, rango } from '../../data-access/mesa';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

// Tamaño de la grilla cuando el aula todavía no tiene mesas.
const FILAS_INICIALES = 5;
const COLUMNAS_INICIALES = 6;

/**
 * Qué hace un clic sobre la grilla:
 * - 'mesas': agrega o quita una mesa.
 * - 'computadoras': pone o saca la computadora de una mesa (solo en laboratorios).
 */
type ModoEdicion = 'mesas' | 'computadoras';

/** HU-31 (TT-31-03): editor visual para que el administrador agregue o quite mesas del aula. */
@Component({
  imports: [],
  selector: 'app-mesa-editor',
  styleUrl: './mesa-editor.css',
  templateUrl: './mesa-editor.html',
})
export default class MesaEditor implements OnInit {
  private readonly aulaClient = inject(AulaClient);
  private readonly mesaClient = inject(MesaClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);

  protected readonly idAula = this.route.snapshot.paramMap.get('id')!;
  protected readonly aula = signal<Aula | null>(null);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal('');

  protected readonly maxFilas = MAX_FILAS;
  protected readonly maxColumnas = MAX_COLUMNAS;
  protected readonly filas = signal(FILAS_INICIALES);
  protected readonly columnas = signal(COLUMNAS_INICIALES);
  protected readonly indicesFilas = computed(() => rango(this.filas()));
  protected readonly indicesColumnas = computed(() => rango(this.columnas()));

  // Solo los laboratorios pueden tener computadoras.
  protected readonly esLaboratorio = computed(() => {
    const aula = this.aula();
    return aula !== null && admiteComputadoras(aula.tipo);
  });
  protected readonly modo = signal<ModoEdicion>('mesas');

  // Mesas del diseño que se está editando (todavía sin guardar).
  protected readonly diseno = signal<MesaDiseno[]>([]);
  protected readonly cantidadConComputadora = computed(
    () => this.diseno().filter((m) => m.tieneComputadora).length,
  );

  // Mesas tal como están guardadas. Se usan para saber cuáles tienen avisos abiertos.
  private readonly mesasGuardadas = signal<Mesa[]>([]);

  // Mesas ordenadas como se van a numerar: desde el frente y de izquierda a derecha.
  private readonly disenoOrdenado = computed(() =>
    [...this.diseno()].sort((a, b) => a.fila - b.fila || a.columna - b.columna),
  );

  ngOnInit() {
    this.aulaClient.getAulaById(this.idAula).subscribe({
      next: (aula) => this.aula.set(aula),
      error: (err) => this.error.set(mensajeError(err)),
    });
    this.cargarMesas();
  }

  cargarMesas() {
    this.loading.set(true);
    this.mesaClient.getMesas(this.idAula).subscribe({
      next: (mesas) => {
        this.mesasGuardadas.set(mesas);
        this.diseno.set(
          mesas.map((m) => ({ fila: m.fila, columna: m.columna, tieneComputadora: m.tieneComputadora })),
        );
        // Si ya hay mesas, la grilla arranca con el tamaño justo para mostrarlas.
        if (mesas.length) {
          this.filas.set(Math.max(...mesas.map((m) => m.fila)) + 1);
          this.columnas.set(Math.max(...mesas.map((m) => m.columna)) + 1);
        }
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
  }

  /** Devuelve la mesa del diseño en esa celda, o undefined si está vacía. */
  mesaEn(fila: number, columna: number) {
    return this.diseno().find((m) => m.fila === fila && m.columna === columna);
  }

  tieneAvisos(fila: number, columna: number) {
    return this.mesasGuardadas().some(
      (m) => m.fila === fila && m.columna === columna && m.avisosAbiertos > 0,
    );
  }

  /** Número que va a tener la mesa al guardar el diseño. */
  numeroDe(fila: number, columna: number) {
    return this.disenoOrdenado().findIndex((m) => m.fila === fila && m.columna === columna) + 1;
  }

  etiquetaCelda(fila: number, columna: number) {
    const lugar = `Fila ${fila + 1}, columna ${columna + 1}`;
    const mesa = this.mesaEn(fila, columna);
    if (!mesa) {
      return this.modo() === 'mesas'
        ? `${lugar}: vacía. Clic para agregar una mesa.`
        : `${lugar}: vacía.`;
    }
    const descripcion = `${lugar}: mesa ${this.numeroDe(fila, columna)}`;
    const computadora = mesa.tieneComputadora ? ' con computadora' : '';
    const accion =
      this.modo() === 'mesas'
        ? 'Clic para quitarla.'
        : mesa.tieneComputadora
          ? 'Clic para sacarle la computadora.'
          : 'Clic para ponerle computadora.';
    return `${descripcion}${computadora}. ${accion}`;
  }

  /** Clic en una celda: depende del modo de edición. */
  alClickearCelda(fila: number, columna: number) {
    if (this.modo() === 'mesas') {
      this.alternarMesa(fila, columna);
    } else {
      this.alternarComputadora(fila, columna);
    }
  }

  /** Si la celda está vacía agrega una mesa; si tiene una, la quita. */
  alternarMesa(fila: number, columna: number) {
    if (this.mesaEn(fila, columna)) {
      this.quitarMesas((m) => m.fila === fila && m.columna === columna);
    } else {
      this.error.set('');
      this.diseno.update((lista) => [...lista, { fila, columna, tieneComputadora: false }]);
    }
  }

  /** Pone o saca la computadora de una mesa. Las celdas vacías no hacen nada. */
  alternarComputadora(fila: number, columna: number) {
    if (!this.mesaEn(fila, columna)) return;
    this.error.set('');
    this.diseno.update((lista) =>
      lista.map((m) =>
        m.fila === fila && m.columna === columna ? { ...m, tieneComputadora: !m.tieneComputadora } : m,
      ),
    );
  }

  /** Atajo para laboratorios: pone o saca la computadora de todas las mesas. */
  computadoraEnTodas(tieneComputadora: boolean) {
    this.error.set('');
    this.diseno.update((lista) => lista.map((m) => ({ ...m, tieneComputadora })));
  }

  agregarFila() {
    if (this.filas() < MAX_FILAS) this.filas.update((n) => n + 1);
  }

  quitarFila() {
    const ultimaFila = this.filas() - 1;
    if (ultimaFila > 0 && this.quitarMesas((m) => m.fila === ultimaFila)) {
      this.filas.update((n) => n - 1);
    }
  }

  agregarColumna() {
    if (this.columnas() < MAX_COLUMNAS) this.columnas.update((n) => n + 1);
  }

  quitarColumna() {
    const ultimaColumna = this.columnas() - 1;
    if (ultimaColumna > 0 && this.quitarMesas((m) => m.columna === ultimaColumna)) {
      this.columnas.update((n) => n - 1);
    }
  }

  /** Pone una mesa en todas las celdas de la grilla (las que ya estaban conservan su computadora). */
  completarGrilla() {
    this.error.set('');
    const todas: MesaDiseno[] = [];
    for (const fila of this.indicesFilas()) {
      for (const columna of this.indicesColumnas()) {
        const existente = this.mesaEn(fila, columna);
        todas.push({ fila, columna, tieneComputadora: existente?.tieneComputadora ?? false });
      }
    }
    this.diseno.set(todas);
  }

  vaciarGrilla() {
    this.quitarMesas(() => true);
  }

  /**
   * Quita del diseño las mesas que cumplen la condición.
   * Si alguna tiene avisos sin resolver no quita ninguna y devuelve false.
   */
  private quitarMesas(condicion: (m: MesaDiseno) => boolean): boolean {
    const aQuitar = this.diseno().filter(condicion);
    if (aQuitar.some((m) => this.tieneAvisos(m.fila, m.columna))) {
      this.error.set(
        'No se pueden quitar mesas con avisos sin resolver. Resolvelos desde el mapa del aula.',
      );
      return false;
    }
    this.error.set('');
    this.diseno.update((lista) => lista.filter((m) => !condicion(m)));
    return true;
  }

  guardar() {
    if (this.saving()) return;
    this.saving.set(true);
    this.error.set('');
    this.mesaClient.guardarDistribucion(this.idAula, this.diseno()).subscribe({
      next: () => {
        this.saving.set(false);
        this.notificationService.show('Diseño de mesas guardado.');
        this.router.navigate(ROUTE_COMMANDS.mapaAula(this.idAula));
      },
      error: (err) => {
        this.saving.set(false);
        this.error.set(mensajeError(err));
      },
    });
  }

  volver() {
    this.router.navigate(ROUTE_COMMANDS.aulas);
  }
}
