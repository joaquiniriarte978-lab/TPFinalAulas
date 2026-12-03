export interface Materia {
  id: number;
  nombre: string;
  requiereLaboratorio: boolean;
  tomosSemanales: number;
}
export type MateriaInput = Omit<Materia, 'id'>;
