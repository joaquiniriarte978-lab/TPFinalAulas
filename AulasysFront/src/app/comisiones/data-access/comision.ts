export type Turno = 'MAÑANA' | 'TARDE' | 'NOCHE';
export type DiaSemana = 'LUNES' | 'MARTES' | 'MIERCOLES' | 'JUEVES' | 'VIERNES' | 'SABADO';
export type BloqueHorario =
  | 'BLOQUE_1'
  | 'BLOQUE_2'
  | 'BLOQUE_3'
  | 'BLOQUE_4'
  | 'BLOQUE_5'
  | 'BLOQUE_6';

export interface BloqueHorarioInfo {
  codigo: BloqueHorario;
  turno: Turno;
  horaInicio: string;
  horaFin: string;
  etiqueta: string;
}

export const TURNOS: Turno[] = ['MAÑANA', 'TARDE', 'NOCHE'];
export const DIAS: DiaSemana[] = ['LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO'];
export const BLOQUES: BloqueHorarioInfo[] = [
  { codigo: 'BLOQUE_1', turno: 'MAÑANA', horaInicio: '08:30', horaFin: '10:30', etiqueta: '08:30 – 10:30' },
  { codigo: 'BLOQUE_2', turno: 'MAÑANA', horaInicio: '11:00', horaFin: '13:00', etiqueta: '11:00 – 13:00' },
  { codigo: 'BLOQUE_3', turno: 'TARDE', horaInicio: '13:30', horaFin: '15:30', etiqueta: '13:30 – 15:30' },
  { codigo: 'BLOQUE_4', turno: 'TARDE', horaInicio: '16:00', horaFin: '18:00', etiqueta: '16:00 – 18:00' },
  { codigo: 'BLOQUE_5', turno: 'NOCHE', horaInicio: '18:30', horaFin: '20:30', etiqueta: '18:30 – 20:30' },
  { codigo: 'BLOQUE_6', turno: 'NOCHE', horaInicio: '21:00', horaFin: '23:00', etiqueta: '21:00 – 23:00' },
];

export function bloquesPorTurno(turno: Turno): BloqueHorarioInfo[] {
  return BLOQUES.filter((b) => b.turno === turno);
}

export function buscarBloquePorHoras(horaInicio: string, horaFin: string): BloqueHorarioInfo | undefined {
  const inicio = horaInicio.slice(0, 5);
  const fin = horaFin.slice(0, 5);
  return BLOQUES.find((b) => b.horaInicio === inicio && b.horaFin === fin);
}

export interface ClaseFija {
  id: number;
  id_comision: number;
  id_aula: number;
  aulaNombre: string;
  diaSemana: DiaSemana;
  bloqueHorario: BloqueHorario;
  bloqueEtiqueta?: string;
  horaInicio: string;
  horaFin: string;
}

export interface ClaseFijaInput {
  id?: number;
  id_comision: number;
  id_aula: number;
  diaSemana: DiaSemana;
  bloqueHorario: BloqueHorario;
}

export interface ComisionInput {
  id_profesor: number;
  id_materia: number;
  cantAlumnos: number;
  horario: Turno;
  fechaInicio: string;
  fechaFin: string;
}

export interface Comision extends ComisionInput {
  id: number;
  profesorNombre: string;
  materiaNombre: string;
  tomosSemanales: number;
  claseFija: ClaseFija | null;
  clasesFijas: ClaseFija[];
}
