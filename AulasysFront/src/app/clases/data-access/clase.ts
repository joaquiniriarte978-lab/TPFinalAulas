export interface Clase {
  comisionId: number | null;
  materiaId: number;
  materiaNombre: string;
  profesorNombre: string;
  aulaId: number;
  aulaNombre: string;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  origen: 'CLASE_FIJA' | 'RESERVA' | 'TUTORIA';
  favorita: boolean;
}

export const ORIGEN_CLASE: Record<Clase['origen'], string> = {
  CLASE_FIJA: 'Clase semanal',
  RESERVA: 'Reserva puntual',
  TUTORIA: 'Tutoría',
};
