

export interface ReservaInput {
  id_comision: number | null;
  id_materia_tutoria: number | null;
  id_aula: number;
  fecha: string;
  horaInicio: string;
  horaFin: string;
  liberarClaseFija: boolean;
  mantenerClaseFija: boolean;
}
export interface Reserva extends Omit<ReservaInput, 'liberarClaseFija' | 'mantenerClaseFija'> {
  id: number;
  aulaNombre: string;
  materiaNombre: string;
  profesorNombre: string;
  estadoReserva: 'RESERVADA' | 'FINALIZADA';
  propia: boolean;
  editable: boolean;
}





