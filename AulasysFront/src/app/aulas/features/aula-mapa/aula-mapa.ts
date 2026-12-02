import { Component, inject, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { AulaClient } from '../../data-access/aula-client';
import { Aula } from '../../data-access/aula';
import { AuthService } from '../../../auth/data-access/auth.service';
import { ROUTE_COMMANDS } from '../../../app.route.segments';
import { mensajeError } from '../../../shared/error-message';
import { MapaMesas } from '../mapa-mesas/mapa-mesas';

/**
 * HU-31: página del mapa abierta desde Aulas, en modo solo consulta.
 * Los problemas de las mesas se reportan desde el apartado Avisos.
 */
@Component({
  imports: [MapaMesas],
  selector: 'app-aula-mapa',
  styleUrl: './aula-mapa.css',
  templateUrl: './aula-mapa.html',
})
export default class AulaMapa implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly aulaClient = inject(AulaClient);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly idAula = this.route.snapshot.paramMap.get('id')!;
  protected readonly aula = signal<Aula | null>(null);
  protected readonly error = signal('');

  ngOnInit() {
    this.aulaClient.getAulaById(this.idAula).subscribe({
      next: (aula) => this.aula.set(aula),
      error: (err) => this.error.set(mensajeError(err)),
    });
  }

  irAlEditor() {
    this.router.navigate(ROUTE_COMMANDS.mesasAula(this.idAula));
  }

  irAAvisos() {
    this.router.navigate(ROUTE_COMMANDS.nuevoAviso);
  }

  volver() {
    this.router.navigate(ROUTE_COMMANDS.aulas);
  }
}
