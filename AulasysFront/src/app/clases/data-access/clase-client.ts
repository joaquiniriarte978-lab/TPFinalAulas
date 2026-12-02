import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Clase } from './clase';

@Service()
export class ClaseClient {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/clases';

  getClases(fecha: string, materiaId = '', aulaId = '', soloFavoritas = false) {
    return this.http.get<Clase[]>(this.baseUrl, {
      params: {
        fecha,
        ...(materiaId ? { materiaId } : {}),
        ...(aulaId ? { aulaId } : {}),
        ...(soloFavoritas ? { soloFavoritas: 'true' } : {}),
      },
    });
  }

  getSemana(desde: string, materiaId = '', aulaId = '', soloFavoritas = false) {
    return this.http.get<Clase[]>(`${this.baseUrl}/semana`, {
      params: {
        desde,
        ...(materiaId ? { materiaId } : {}),
        ...(aulaId ? { aulaId } : {}),
        ...(soloFavoritas ? { soloFavoritas: 'true' } : {}),
      },
    });
  }

  getFavoritas() {
    return this.http.get<number[]>(`${this.baseUrl}/favoritas`);
  }

  marcarFavorita(comisionId: number) {
    return this.http.post<void>(`${this.baseUrl}/favoritas/${comisionId}`, {});
  }

  quitarFavorita(comisionId: number) {
    return this.http.delete<void>(`${this.baseUrl}/favoritas/${comisionId}`);
  }
}
