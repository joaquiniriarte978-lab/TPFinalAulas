export type EstadoAviso = 'PENDIENTE' | 'EN_REVISION' | 'RESUELTO';

export const ESTADOS: Record<EstadoAviso, string> = {
  PENDIENTE: 'Pendiente',
  EN_REVISION: 'En revisión',
  RESUELTO: 'Resuelto',
};

export const ESTADO_KEYS: EstadoAviso[] = ['PENDIENTE', 'EN_REVISION', 'RESUELTO'];

// HU-31: qué parte de la mesa tiene el problema.
export type ElementoAfectado = 'MESA' | 'COMPUTADORA';

export const ELEMENTOS: Record<ElementoAfectado, string> = {
  MESA: 'Mesa / mobiliario',
  COMPUTADORA: 'Computadora',
};

export interface AvisoInput {
  id_aula: number;
  // null = problema general del aula
  id_mesa: number | null;
  elementoAfectado: ElementoAfectado | null;
  mensaje: string;
}

/** Al editar un aviso solo se cambia el mensaje. */
export interface AvisoEdicion {
  mensaje: string;
}

export interface Aviso {
  id: number;
  idAula: number;
  idUsuario: number;
  aulaNombre: string;
  autorNombre: string;
  propio: boolean;
  mensaje: string;
  fecha: string;
  fechaActualizacion: string | null;
  estado: EstadoAviso;
  idMesa: number | null;
  numeroMesa: number | null;
  elementoAfectado: ElementoAfectado | null;
}

/** Siguiente estado al que el administrador puede pasar un aviso (o null si ya está resuelto). */
export function siguienteEstado(estado: EstadoAviso): EstadoAviso | null {
  if (estado === 'PENDIENTE') return 'EN_REVISION';
  if (estado === 'EN_REVISION') return 'RESUELTO';
  return null;
}
