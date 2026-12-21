import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal, Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it } from 'vitest';
import { App } from './app';
import AulaList from './aulas/features/aula-list/aula-list';
import { AuthService } from './auth/data-access/auth.service';
import Login from './auth/features/login/login';
import AvisoList from './avisos/features/aviso-list/aviso-list';
import ClaseList from './clases/features/clase-list/clase-list';
import ComisionList from './comisiones/features/comision-list/comision-list';
import AccessDenied from './errors/features/access-denied/access-denied';
import NotFound from './errors/features/not-found/not-found';
import MateriaList from './materias/features/materia-list/materia-list';
import ProfesorList from './profesores/features/profesor-list/profesor-list';
import ReservaForm from './reservas/features/reserva-form/reserva-form';
import ReservaList from './reservas/features/reserva-list/reserva-list';
import { ConfirmationService } from './shared/confirmation.service';
import { Shell } from './shared/shell/shell';
import Perfil from './usuarios/features/perfil/perfil';
import UsuarioList from './usuarios/features/usuario-list/usuario-list';

describe('Pantallas de AulaSys', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  const pantallas: [string, Type<unknown>][] = [
    ['Aulas', AulaList],
    ['Gestión de Aulas', Login],
    ['Avisos', AvisoList],
    ['Clases', ClaseList],
    ['Comisiones', ComisionList],
    ['Esta sección es para administradores', AccessDenied],
    ['No encontramos esta página', NotFound],
    ['Materias', MateriaList],
    ['Profesores y materias', ProfesorList],
    ['Reservas', ReservaList],
    ['Mi perfil', Perfil],
    ['Usuarios', UsuarioList],
  ];

  it.each(pantallas)('muestra la pantalla %s', (titulo, componente) => {
    const vista = TestBed.createComponent(componente);
    vista.detectChanges();
    expect(vista.nativeElement.querySelector('h1').textContent.trim()).toBe(titulo);
  });

  it('muestra el estado vacío después de consultar las aulas', () => {
    const vista = TestBed.createComponent(AulaList);
    const http = TestBed.inject(HttpTestingController);
    vista.detectChanges();
    expect(vista.nativeElement.textContent).toContain('Cargando aulas');
    http.expectOne('/api/aulas').flush([]);
    http.expectOne('/api/avisos').flush([]);
    vista.detectChanges();
    expect(vista.nativeElement.textContent).toContain('Todavía no hay aulas');
    http.verify();
  });

  it('informa el error cuando falla la consulta del catálogo', () => {
    const vista = TestBed.createComponent(AulaList);
    const http = TestBed.inject(HttpTestingController);
    vista.detectChanges();
    http.expectOne('/api/aulas').flush('Consulta fallida', { status: 500, statusText: 'Error' });
    http.expectOne('/api/avisos').flush([]);
    vista.detectChanges();
    expect(vista.nativeElement.querySelector('[role="alert"]').textContent).toContain('Consulta fallida');
    http.verify();
  });

  it('identifica los dos campos de acceso y sus mensajes de validación', () => {
    const vista = TestBed.createComponent(Login);
    vista.detectChanges();
    expect(vista.nativeElement.querySelectorAll('app-field-error')).toHaveLength(2);
    expect(vista.nativeElement.querySelector('label[for="password"]')).toBeTruthy();
    expect(vista.nativeElement.querySelector('#password').type).toBe('password');
  });

  it('permite reservar una tutoría sin comisiones y solo muestra las materias propias', async () => {
    TestBed.overrideProvider(AuthService, {
      useValue: {
        user: signal({ rol: 'PROFESOR', materiasIds: [5] }),
        isAdmin: signal(false),
      },
    });
    const vista = TestBed.createComponent(ReservaForm);
    const http = TestBed.inject(HttpTestingController);
    vista.detectChanges();
    http.expectOne('/api/comision/mis-comisiones').flush([]);
    http.expectOne('/api/aulas').flush([{ id: 3, nombre: 'Aula Sur' }]);
    http.expectOne('/api/materias').flush([
      { id: 5, nombre: 'Programación' },
      { id: 6, nombre: 'Física' },
    ]);
    vista.detectChanges();

    function elegir(id: string, valor: string) {
      const campo = vista.nativeElement.querySelector(id);
      campo.value = valor;
      campo.dispatchEvent(new Event('input', { bubbles: true }));
      campo.dispatchEvent(new Event('change', { bubbles: true }));
      vista.detectChanges();
    }

    elegir('#reserva-tipo', 'tutoria');
    expect(vista.nativeElement.querySelector('#reserva-comision')).toBeNull();
    expect(vista.nativeElement.querySelector('#reserva-materia').textContent).not.toContain('Física');
    elegir('#reserva-materia', '5');
    elegir('#reserva-aula', '3');
    elegir('#reserva-bloque', 'BLOQUE_5');
    vista.nativeElement.querySelector('button[type="submit"]').click();
    await vista.whenStable();
    const solicitud = http.expectOne({ method: 'POST', url: '/api/reservas' });
    expect(solicitud.request.body).toMatchObject({
      id_comision: null,
      id_materia_tutoria: 5,
      id_aula: 3,
      horaInicio: '18:30',
      horaFin: '20:30',
    });
    solicitud.flush('Aula ocupada', { status: 400, statusText: 'Error' });
    vista.detectChanges();
    expect(vista.nativeElement.querySelector('[role="alert"]').textContent).toContain('Aula ocupada');
    http.verify();
  });

  it('presenta la navegación principal', () => {
    TestBed.overrideProvider(AuthService, { useValue: { user: signal({ nombre: 'Ana', rol: 'ALUMNO' }), isAdmin: signal(false) } });
    const vista = TestBed.createComponent(Shell);
    vista.detectChanges();
    expect(vista.nativeElement.querySelector('nav[aria-label="Navegación principal"]')).toBeTruthy();
  });

  it('pide confirmación y permite cancelar desde el diálogo', async () => {
    const vista = TestBed.createComponent(App);
    const confirmaciones = TestBed.inject(ConfirmationService);
    vista.detectChanges();
    expect(vista.nativeElement.querySelector('router-outlet')).toBeTruthy();
    const respuesta = confirmaciones.requestConfirmation('¿Eliminar la reserva?');
    vista.detectChanges();
    const dialogo = vista.nativeElement.querySelector('dialog');
    expect(dialogo.textContent).toContain('¿Eliminar la reserva?');
    dialogo.querySelector('button').click();
    expect(await respuesta).toBe(false);
  });
});
