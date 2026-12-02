import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Mesa, MesaDiseno } from './mesa';

@Service()
export class MesaClient {
  private readonly http = inject(HttpClient);

  getMesas(idAula: number | string) {
    return this.http.get<Mesa[]>(`/api/aulas/${idAula}/mesas`);
  }

  guardarDistribucion(idAula: number | string, mesas: MesaDiseno[]) {
    return this.http.put<Mesa[]>(`/api/aulas/${idAula}/mesas`, { mesas });
  }
}
