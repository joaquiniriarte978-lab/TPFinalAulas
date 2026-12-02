import { Component, computed, effect, inject, input, model, signal } from '@angular/core';
import { MesaClient } from '../../data-access/mesa-client';
import { Mesa, rango } from '../../data-access/mesa';
import { AvisoClient } from '../../../avisos/data-access/aviso-client';
import {
  Aviso,
  ELEMENTOS,
  ESTADOS,
  EstadoAviso,
  siguienteEstado,
} from '../../../avisos/data-access/aviso';
import { AuthService } from '../../../auth/data-access/auth.service';
import { ConfirmationService } from '../../../shared/confirmation.service';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';

/**
 * Modos del mapa:
 * - 'consulta': se abre desde Aulas. Solo se mira; el administrador puede avanzar el estado de
 *   los avisos.
 * - 'reporte': se usa dentro del formulario de Avisos para elegir la mesa afectada.
 */
export type ModoMapa = 'consulta' | 'reporte';

/** HU-31: mapa de mesas de un aula, con sus computadoras y sus avisos. */
@Component({
  imports: [],
  selector: 'app-mapa-mesas',
  styleUrl: './mapa-mesas.css',
  templateUrl: './mapa-mesas.html',
})
export class MapaMesas {
  protected readonly auth = inject(AuthService);
  private readonly mesaClient = inject(MesaClient);
  private readonly avisoClient = inject(AvisoClient);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly notificationService = inject(NotificationService);

  readonly idAula = input.required<number | string>();
  readonly modo = input<ModoMapa>('consulta');
  // Mesa elegida. El formulario de avisos la lee con [(mesaSeleccionada)].
  readonly mesaSeleccionada = model<Mesa | null>(null);

  protected readonly mesas = signal<Mesa[]>([]);
  protected readonly avisos = signal<Aviso[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal('');

  protected readonly estados = ESTADOS;
  protected readonly elementos = ELEMENTOS;
  // Texto del botón según el estado al que pasa el aviso.
  protected readonly etiquetaSiguienteEstado: Record<EstadoAviso, string> = {
    PENDIENTE: '',
    EN_REVISION: 'Pasar a revisión',
    RESUELTO: 'Marcar como resuelto',
  };
  protected readonly siguienteEstado = siguienteEstado;

  // Solo el administrador, y solo en modo consulta, cambia el estado de los avisos.
  protected readonly puedeGestionar = computed(
    () => this.modo() === 'consulta' && this.auth.isAdmin(),
  );
  protected readonly hayComputadoras = computed(() => this.mesas().some((m) => m.tieneComputadora));

  // El mapa tiene el tamaño justo para mostrar todas las mesas.
  protected readonly indicesFilas = computed(() =>
    rango(Math.max(0, ...this.mesas().map((m) => m.fila + 1))),
  );
  protected readonly indicesColumnas = computed(() =>
    rango(Math.max(0, ...this.mesas().map((m) => m.columna + 1))),
  );

  // Datos actualizados de la mesa elegida (después de recargar el mapa).
  protected readonly mesaActual = computed(
    () => this.mesas().find((m) => m.id === this.mesaSeleccionada()?.id) ?? null,
  );

  protected readonly avisosAbiertos = computed(() =>
    this.avisos().filter((a) => a.estado !== 'RESUELTO'),
  );

  // Historial de la mesa elegida: primero los abiertos, después los resueltos.
  protected readonly avisosDeLaMesa = computed(() =>
    this.avisos()
      .filter((a) => a.idMesa !== null && a.idMesa === this.mesaActual()?.id)
      .sort((a, b) => Number(a.estado === 'RESUELTO') - Number(b.estado === 'RESUELTO')),
  );

  constructor() {
    // Cada vez que cambia el aula (por ejemplo, al elegir otra en Avisos) se vuelve a cargar.
    effect(() => this.cargarMapa(this.idAula()));
  }

  /** Trae las mesas (con cuántos avisos abiertos tiene cada una) y los avisos del aula. */
  cargarMapa(idAula: number | string) {
    this.loading.set(true);
    this.error.set('');
    this.mesaClient.getMesas(idAula).subscribe({
      next: (mesas) => {
        this.mesas.set(mesas);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
    this.avisoClient.getAvisosDelAula(idAula).subscribe({
      next: (avisos) => this.avisos.set(avisos),
      error: (err) => this.error.set(mensajeError(err)),
    });
  }

  mesaEn(fila: number, columna: number) {
    return this.mesas().find((m) => m.fila === fila && m.columna === columna);
  }

  seleccionarMesa(mesa: Mesa | null) {
    this.mesaSeleccionada.set(mesa);
  }

  seleccionarMesaPorId(idMesa: number | null) {
    this.seleccionarMesa(this.mesas().find((m) => m.id === idMesa) ?? null);
  }

  etiquetaMesa(mesa: Mesa) {
    const computadora = mesa.tieneComputadora ? ', con computadora' : '';
    const avisos =
      mesa.avisosAbiertos === 0
        ? 'sin avisos abiertos'
        : mesa.avisosAbiertos === 1
          ? '1 aviso abierto'
          : `${mesa.avisosAbiertos} avisos abiertos`;
    return `Mesa ${mesa.numero}${computadora}, ${avisos}`;
  }

  /** El administrador pasa el aviso al siguiente estado: pendiente → en revisión → resuelto. */
  async avanzarEstado(aviso: Aviso) {
    const destino = siguienteEstado(aviso.estado);
    if (!destino) return;

    const confirmed = await this.confirmationService.requestConfirmation(
      `¿Pasar el aviso a "${ESTADOS[destino].toLowerCase()}"?`,
    );
    if (!confirmed) return;

    this.avisoClient.cambiarEstado(aviso.id, destino).subscribe({
      next: () => {
        this.notificationService.show(`Aviso marcado como ${ESTADOS[destino].toLowerCase()}.`);
        this.cargarMapa(this.idAula());
      },
      error: (err) => this.error.set(mensajeError(err)),
    });
  }
}
