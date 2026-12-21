import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AulaClient } from '../../../aulas/data-access/aula-client';
import { Aula, TIPOS_AULA, TipoAula } from '../../../aulas/data-access/aula';
import { ClaseClient } from '../../../clases/data-access/clase-client';
import { Clase, ORIGEN_CLASE } from '../../../clases/data-access/clase';
import { ReservaClient } from '../../../reservas/data-access/reserva-client';
import { ComisionClient } from '../../../comisiones/data-access/comision-client';
import {
  BLOQUES,
  BloqueHorario,
  BloqueHorarioInfo,
  Comision,
} from '../../../comisiones/data-access/comision';
import { MateriaClient } from '../../../materias/data-access/materia-client';
import { Materia } from '../../../materias/data-access/materia';
import { AvisoClient } from '../../../avisos/data-access/aviso-client';
import { Aviso } from '../../../avisos/data-access/aviso';
import { AuthService } from '../../../auth/data-access/auth.service';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { ConfirmationService } from '../../../shared/confirmation.service';
import { NotificationService } from '../../../shared/notification.service';
import { mensajeError } from '../../../shared/error-message';
import {
  ACCESOS_EDIFICIO,
  buscarEspacioPlano,
  ESPACIOS_PLANO,
  EspacioPlano,
  espaciosDePiso,
  PisoCodigo,
  PISOS,
  zonasDePiso,
} from '../../data-access/plano-espacios';

type FiltroEstado = 'todos' | 'libres' | 'ocupadas';

function fechaHoyIso(): string {
  const ahora = new Date();
  return `${ahora.getFullYear()}-${String(ahora.getMonth() + 1).padStart(2, '0')}-${String(ahora.getDate()).padStart(2, '0')}`;
}

function fechaHabilInicial(): string {
  const d = new Date();
  if (d.getDay() === 0) {
    d.setDate(d.getDate() + 1);
  }
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function horaActualTexto(): string {
  const d = new Date();
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}

function bloqueInicial(): BloqueHorario {
  const ahora = new Date();
  if (ahora.getDay() === 0) return 'BLOQUE_1';
  const hhmm = horaActualTexto();
  const proximo = BLOQUES.find((b) => b.horaFin > hhmm);
  return proximo ? proximo.codigo : 'BLOQUE_1';
}

function esLaboratorio(tipo: TipoAula): boolean {
  return (
    tipo === 'LABORATORIO' || tipo === 'LABORATORIO_TEXTIL' || tipo === 'LABORATORIO_IDIOMAS'
  );
}

@Component({
  imports: [],
  selector: 'app-plano-view',
  styleUrl: './plano-view.css',
  templateUrl: './plano-view.html',
})
export default class PlanoView implements OnInit {
  protected readonly origenClase = ORIGEN_CLASE;
  protected readonly auth = inject(AuthService);
  private readonly aulaClient = inject(AulaClient);
  private readonly claseClient = inject(ClaseClient);
  private readonly reservaClient = inject(ReservaClient);
  private readonly comisionClient = inject(ComisionClient);
  private readonly materiaClient = inject(MateriaClient);
  private readonly avisoClient = inject(AvisoClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly notificationService = inject(NotificationService);

  protected readonly pisos = PISOS;
  protected readonly bloques = BLOQUES;
  protected readonly tiposAula = TIPOS_AULA;

  protected readonly piso = signal<PisoCodigo>('PB');
  protected readonly fecha = signal(fechaHabilInicial());
  protected readonly bloqueCodigo = signal<BloqueHorario>(bloqueInicial());
  protected readonly filtroEstado = signal<FiltroEstado>('todos');
  protected readonly busqueda = signal('');
  protected readonly zoom = signal(100);

  protected readonly aulas = signal<Aula[]>([]);
  protected readonly clases = signal<Clase[]>([]);
  protected readonly comisiones = signal<Comision[]>([]);
  protected readonly materias = signal<Materia[]>([]);
  protected readonly avisos = signal<Aviso[]>([]);

  protected readonly espacioSeleccionado = signal<EspacioPlano | null>(null);
  protected readonly comisionId = signal('');

  protected readonly loading = signal(false);
  protected readonly cargandoPlano = signal(false);
  protected readonly submitting = signal(false);
  protected readonly error = signal('');
  protected readonly reservaError = signal('');

  protected readonly puedeGestionar = computed(
    () => this.auth.user()?.rol === 'ADMIN' || this.auth.user()?.rol === 'PROFESOR',
  );

  protected readonly bloqueActual = computed(
    () => BLOQUES.find((b) => b.codigo === this.bloqueCodigo()) ?? BLOQUES[0],
  );

  protected readonly esDomingo = computed(() => {
    const f = this.fecha();
    if (!f) return false;
    return new Date(`${f}T12:00:00`).getDay() === 0;
  });

  protected readonly bloqueYaComenzo = computed(() => {
    const f = this.fecha();
    const hoy = fechaHoyIso();
    if (f < hoy) return true;
    if (f > hoy) return false;
    return this.bloqueActual().horaInicio <= horaActualTexto();
  });

  protected readonly espaciosPiso = computed(() => espaciosDePiso(this.piso()));
  protected readonly zonasPiso = computed(() => zonasDePiso(this.piso()));
  protected readonly accesosPiso = computed(() =>
    ACCESOS_EDIFICIO.filter((a) => a.piso === this.piso()),
  );

  protected readonly aulasPorCodigo = computed(() => {
    const mapa = new Map<string, Aula>();
    for (const a of this.aulas()) {
      if (a.codigoPlano) {
        mapa.set(a.codigoPlano.toUpperCase(), a);
      }
    }
    return mapa;
  });

  protected readonly faltanAulasDelPlano = computed(() => {
    const vinculadas = this.aulasPorCodigo();
    return ESPACIOS_PLANO.some((e) => !vinculadas.has(e.codigoPlano));
  });

  protected readonly resumenPiso = computed(() => {
    const lista = this.espaciosPiso();
    let libres = 0;
    let ocupadas = 0;
    let sinVincular = 0;
    for (const e of lista) {
      const aula = this.aulaDe(e);
      if (!aula) {
        sinVincular++;
      } else if (this.claseActivaDe(aula.id)) {
        ocupadas++;
      } else {
        libres++;
      }
    }
    return { libres, ocupadas, sinVincular, total: lista.length };
  });

  protected readonly aulaSeleccionada = computed(() => {
    const esp = this.espacioSeleccionado();
    return esp ? (this.aulaDe(esp) ?? null) : null;
  });

  protected readonly claseSeleccionada = computed(() => {
    const aula = this.aulaSeleccionada();
    return aula ? (this.claseActivaDe(aula.id) ?? null) : null;
  });

  protected readonly agendaAulaSeleccionada = computed(() => {
    const aula = this.aulaSeleccionada();
    if (!aula) return [];
    return BLOQUES.map((bloque) => ({
      bloque,
      clase: this.claseEnBloque(aula.id, bloque) ?? null,
    }));
  });

  protected readonly opcionesComision = computed(() => {
    const aula = this.aulaSeleccionada();
    const bloque = this.bloqueActual();
    const fecha = this.fecha();
    if (!aula) return [];
    return this.comisiones().map((comision) => ({
      comision,
      motivo: this.motivoIncompatibilidad(comision, aula, bloque, fecha),
    }));
  });

  protected readonly hayComisionCompatible = computed(() =>
    this.opcionesComision().some((op) => !op.motivo),
  );

  ngOnInit() {
    const paramFecha = this.route.snapshot.queryParamMap.get('fecha');
    const paramInicio = this.route.snapshot.queryParamMap.get('inicio');
    const paramEspacio = this.route.snapshot.queryParamMap.get('espacio');

    if (paramFecha) {
      this.fecha.set(paramFecha);
    }
    if (paramInicio) {
      const encontrado = BLOQUES.find((b) => b.horaInicio === paramInicio.slice(0, 5));
      if (encontrado) this.bloqueCodigo.set(encontrado.codigo);
    }
    if (paramEspacio) {
      const esp = buscarEspacioPlano(paramEspacio.toUpperCase());
      if (esp) {
        this.piso.set(esp.piso);
        this.espacioSeleccionado.set(esp);
      }
    }

    this.cargarBase();
    this.cargarOcupacion();
  }

  cargarBase() {
    this.aulaClient.getAllAulas().subscribe({
      next: (aulas) => {
        this.aulas.set(aulas);
        const paramAula = this.route.snapshot.queryParamMap.get('aula');
        if (paramAula && !this.espacioSeleccionado()) {
          const aulaBuscada = aulas.find((a) => String(a.id) === paramAula);
          const esp = buscarEspacioPlano(aulaBuscada?.codigoPlano);
          if (esp) {
            this.piso.set(esp.piso);
            this.espacioSeleccionado.set(esp);
          }
        }
        this.ajustarComisionSugerida();
      },
      error: (err) => this.error.set(mensajeError(err)),
    });

    if (this.puedeGestionar()) {
      this.materiaClient.getAllMaterias().subscribe({
        next: (materias) => {
          this.materias.set(materias);
          this.ajustarComisionSugerida();
        },
        error: () => {},
      });

      const comisiones$ = this.auth.isAdmin()
        ? this.comisionClient.getAllComisiones()
        : this.comisionClient.getMisComisiones();

      comisiones$.subscribe({
        next: (lista) => {
          this.comisiones.set(lista);
          this.ajustarComisionSugerida();
        },
        error: () => {},
      });

      this.avisoClient.getAllAvisos().subscribe({
        next: (avisos) => this.avisos.set(avisos),
        error: () => {},
      });
    }
  }

  cargarOcupacion() {
    if (!this.fecha()) return;
    this.loading.set(true);
    this.error.set('');
    this.reservaError.set('');

    if (this.esDomingo()) {
      this.clases.set([]);
      this.loading.set(false);
      return;
    }

    this.claseClient.getClases(this.fecha()).subscribe({
      next: (data) => {
        this.clases.set(data);
        this.loading.set(false);
        this.ajustarComisionSugerida();
      },
      error: (err) => {
        this.error.set(mensajeError(err));
        this.loading.set(false);
      },
    });
  }

  cambiarPiso(nuevoPiso: PisoCodigo) {
    if (this.piso() === nuevoPiso) return;
    this.piso.set(nuevoPiso);
    if (this.espacioSeleccionado()?.piso !== nuevoPiso) {
      this.espacioSeleccionado.set(null);
      this.reservaError.set('');
    }
  }

  cambiarFecha(nuevaFecha: string) {
    this.fecha.set(nuevaFecha);
    this.cargarOcupacion();
  }

  cambiarBloque(codigo: string) {
    this.bloqueCodigo.set(codigo as BloqueHorario);
    this.reservaError.set('');
    this.ajustarComisionSugerida();
  }

  cambiarFiltroEstado(valor: string) {
    if (valor === 'todos' || valor === 'libres' || valor === 'ocupadas') {
      this.filtroEstado.set(valor);
    }
  }

  seleccionarEspacio(espacio: EspacioPlano | null) {
    this.espacioSeleccionado.set(espacio);
    this.reservaError.set('');
    this.ajustarComisionSugerida();
  }

  ajustarZoom(delta: number) {
    this.zoom.update((actual) => Math.min(150, Math.max(100, actual + delta)));
  }

  aulaDe(espacio: EspacioPlano): Aula | undefined {
    return this.aulasPorCodigo().get(espacio.codigoPlano);
  }

  claseEnBloque(aulaId: number, bloque: BloqueHorarioInfo): Clase | undefined {
    return this.clases().find(
      (c) =>
        c.aulaId === aulaId &&
        c.horaInicio.slice(0, 5) < bloque.horaFin &&
        c.horaFin.slice(0, 5) > bloque.horaInicio,
    );
  }

  claseActivaDe(aulaId: number): Clase | undefined {
    if (this.esDomingo()) return undefined;
    return this.claseEnBloque(aulaId, this.bloqueActual());
  }

  estadoVisual(espacio: EspacioPlano): 'libre' | 'ocupada-fija' | 'ocupada-reserva' | 'sin-vincular' {
    const aula = this.aulaDe(espacio);
    if (!aula) return 'sin-vincular';
    const clase = this.claseActivaDe(aula.id);
    if (!clase) return 'libre';
    return clase.origen !== 'CLASE_FIJA' ? 'ocupada-reserva' : 'ocupada-fija';
  }

  coincideFiltro(espacio: EspacioPlano): boolean {
    const aula = this.aulaDe(espacio);
    const clase = aula ? this.claseActivaDe(aula.id) : undefined;
    const estado = this.filtroEstado();

    if (estado === 'libres' && (!aula || !!clase)) return false;
    if (estado === 'ocupadas' && !clase) return false;

    const q = this.busqueda().trim().toLowerCase();
    if (!q) return true;

    const texto = [
      espacio.etiqueta,
      espacio.nombreSugerido,
      aula?.nombre ?? '',
      clase?.materiaNombre ?? '',
      clase?.profesorNombre ?? '',
    ]
      .join(' ')
      .toLowerCase();

    return texto.includes(q);
  }

  avisosAbiertosDe(aulaId: number): number {
    return this.avisos().filter((a) => a.idAula === aulaId && a.estado !== 'RESUELTO').length;
  }

  tituloCorto(espacio: EspacioPlano): string {
    const aula = this.aulaDe(espacio);
    if (aula && aula.nombre !== espacio.nombreSugerido) {
      return this.recortar(aula.nombre, espacio.w);
    }
    return this.recortar(espacio.etiqueta, espacio.w);
  }

  detalleCorto(espacio: EspacioPlano): string {
    const aula = this.aulaDe(espacio);
    if (!aula) return 'Sin cargar';
    if (this.esDomingo()) return `${aula.capacidad} lug.`;
    const clase = this.claseActivaDe(aula.id);
    if (clase) return this.recortar(clase.materiaNombre, espacio.w);
    return espacio.w >= 76 ? `Libre · ${aula.capacidad}p` : `${aula.capacidad}p`;
  }

  subdetalleCorto(espacio: EspacioPlano): string {
    const aula = this.aulaDe(espacio);
    if (!aula) return espacio.subetiqueta;
    const clase = this.claseActivaDe(aula.id);
    if (clase) {
      return this.recortar(clase.profesorNombre, espacio.w);
    }
    return this.recortar(espacio.subetiqueta, espacio.w);
  }

  recortar(texto: string, anchoCaja: number): string {
    const max = Math.max(6, Math.floor((anchoCaja - 12) / 5.9));
    return texto.length > max ? `${texto.slice(0, max - 1)}…` : texto;
  }

  etiquetaAccesible(espacio: EspacioPlano): string {
    const aula = this.aulaDe(espacio);
    if (!aula) return `${espacio.nombreSugerido}, sin registrar en el sistema`;
    const clase = this.claseActivaDe(aula.id);
    if (clase) {
      return `${aula.nombre}, ocupada por ${clase.materiaNombre} con ${clase.profesorNombre}`;
    }
    return `${aula.nombre}, disponible, capacidad ${aula.capacidad} personas`;
  }

  labelTipo(tipo: TipoAula): string {
    return this.tiposAula.find((t) => t.value === tipo)?.label ?? tipo;
  }

  private motivoIncompatibilidad(
    comision: Comision,
    aula: Aula,
    bloque: BloqueHorarioInfo,
    fecha: string,
  ): string | null {
    if (comision.horario !== bloque.turno) {
      return `Turno ${comision.horario}`;
    }
    if (fecha < comision.fechaInicio || fecha > comision.fechaFin) {
      return 'Fuera de cursada';
    }
    if (aula.capacidad < comision.cantAlumnos) {
      return `${comision.cantAlumnos} alumnos (supera cap.)`;
    }
    const materia = this.materias().find((m) => m.id === comision.id_materia);
    if (materia?.requiereLaboratorio && !esLaboratorio(aula.tipo)) {
      return 'Requiere laboratorio';
    }
    return null;
  }

  private ajustarComisionSugerida() {
    const opciones = this.opcionesComision();
    const actual = Number(this.comisionId());
    if (opciones.some((op) => op.comision.id === actual && !op.motivo)) return;
    const primera = opciones.find((op) => !op.motivo);
    this.comisionId.set(primera ? String(primera.comision.id) : '');
  }

  cargarAulasEdificio() {
    if (!this.auth.isAdmin() || this.cargandoPlano()) return;
    this.cargandoPlano.set(true);
    this.error.set('');
    this.aulaClient.cargarAulasPlano().subscribe({
      next: (aulas) => {
        this.aulas.set(aulas);
        this.cargandoPlano.set(false);
        this.notificationService.show('Se cargaron las aulas del edificio en el sistema.');
        this.ajustarComisionSugerida();
      },
      error: (err) => {
        this.cargandoPlano.set(false);
        this.error.set(mensajeError(err));
      },
    });
  }

  reservarTutoria(aula: number) {
    this.router.navigate(ROUTE_COMMANDS.nuevaReserva, {
      queryParams: { tipo: 'tutoria', aula, fecha: this.fecha(), bloque: this.bloqueCodigo() },
    });
  }

  reservarDesdePlano(liberar = false, mantener = false) {
    if (this.submitting()) return;
    const aula = this.aulaSeleccionada();
    const bloque = this.bloqueActual();
    const idComision = Number(this.comisionId());

    if (!aula || !idComision) {
      this.reservaError.set('Seleccioná una comisión compatible para reservar.');
      return;
    }

    this.submitting.set(true);
    this.reservaError.set('');

    this.reservaClient
      .addReserva({
        id_comision: idComision,
        id_materia_tutoria: null,
        id_aula: aula.id,
        fecha: this.fecha(),
        horaInicio: bloque.horaInicio,
        horaFin: bloque.horaFin,
        liberarClaseFija: liberar,
        mantenerClaseFija: mantener,
      })
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.notificationService.show(`Reserva confirmada en ${aula.nombre}.`);
          this.cargarOcupacion();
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
              this.reservarDesdePlano(true, false);
            } else if (respuesta === 'extra') {
              this.reservarDesdePlano(false, true);
            }
          } else {
            this.reservaError.set(msg);
          }
        },
      });
  }

  irAlMapaMesas(aula: Aula) {
    this.router.navigate(ROUTE_COMMANDS.mapaAula(aula.id));
  }

  irACrearAula() {
    this.router.navigate(ROUTE_COMMANDS.nuevaAula);
  }
}
