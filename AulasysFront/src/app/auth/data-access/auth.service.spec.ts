import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiInterceptor } from '../../shared/data-access/api.interceptor';
import { AuthService } from './auth.service';

describe('Sesión con JWT', () => {
  let auth: AuthService;
  let http: HttpClient;
  let peticiones: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([apiInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigate: vi.fn() } },
      ],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
    peticiones = TestBed.inject(HttpTestingController);
  });

  afterEach(() => peticiones.verify());

  function ingresar() {
    auth.login(' invitado ', 'invitado').subscribe();
    const login = peticiones.expectOne({ method: 'POST', url: '/api/auth/login' });
    expect(login.request.headers.has('Authorization')).toBe(false);
    expect(login.request.body).toEqual({ username: 'invitado', password: 'invitado' });
    login.flush({ token: 'token-de-prueba' });
    const perfil = peticiones.expectOne('/api/usuarios/me');
    expect(perfil.request.headers.get('Authorization')).toBe('Bearer token-de-prueba');
    perfil.flush({ nombre: 'invitado', rol: 'ALUMNO' });
  }

  it('envía el token solo a la API del proyecto', () => {
    ingresar();
    http.get('/api/aulas').subscribe();
    const aulas = peticiones.expectOne('/api/aulas');
    expect(aulas.request.headers.get('Authorization')).toBe('Bearer token-de-prueba');
    aulas.flush([]);
    http.get('https://ejemplo.invalid/api/aulas').subscribe();
    const externa = peticiones.expectOne('https://ejemplo.invalid/api/aulas');
    expect(externa.request.headers.has('Authorization')).toBe(false);
    externa.flush([]);
  });

  it('conserva la sesión ante un 403 y la cierra ante un 401', () => {
    ingresar();
    http.get('/api/usuarios').subscribe({ error: () => {} });
    peticiones.expectOne('/api/usuarios').flush(null, { status: 403, statusText: 'Forbidden' });
    expect(auth.user()?.rol).toBe('ALUMNO');
    http.get('/api/aulas').subscribe({ error: () => {} });
    peticiones.expectOne('/api/aulas').flush(null, { status: 401, statusText: 'Unauthorized' });
    expect(auth.token()).toBeNull();
    expect(auth.user()).toBeNull();
  });
});
