// HU-31: el mapa de un aula es una grilla. Cada mesa ocupa una celda (fila, columna).
// Las filas y columnas empiezan en 0 y la fila 0 es la más cercana al frente del aula.

export interface Mesa {
  id: number;
  fila: number;
  columna: number;
  numero: number;
  tieneComputadora: boolean;
  avisosAbiertos: number;
}

/** Una mesa del diseño que arma el administrador en el editor (todavía sin guardar). */
export interface MesaDiseno {
  fila: number;
  columna: number;
  tieneComputadora: boolean;
}

export const MAX_FILAS = 15;
export const MAX_COLUMNAS = 15;

/** Devuelve [0, 1, ..., cantidad - 1]. Sirve para recorrer las filas y columnas en el template. */
export function rango(cantidad: number): number[] {
  return Array.from({ length: cantidad }, (_, i) => i);
}
