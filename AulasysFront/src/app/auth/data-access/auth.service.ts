import { computed, inject, Service, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { switchMap, tap } from 'rxjs';
import { Usuario } from '../../usuarios/data-access/usuario';
import { ROUTE_COMMANDS } from '../../app.route.segments';


@Service()
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly currentUser = signal<Usuario | null>(null);
  readonly user = this.currentUser.asReadonly();
  readonly isAdmin = computed(() => this.user()?.rol === 'ADMIN');

  private readonly accessToken = signal<string | null>(null);
  readonly token = this.accessToken.asReadonly();

  readonly notice = signal('');

  login(username: string, password: string) {
    return this.http.post<{ token: string }>('/api/auth/login', { username: username.trim(), password }).pipe(
      switchMap(({ token }) =>
        this.http.get<Usuario>('/api/usuarios/me', { headers: { Authorization: `Bearer ${token}` } }).pipe(
          tap((user) => {
            this.accessToken.set(token);
            this.currentUser.set(user);
            this.notice.set('');
          }),
        ),
      ),
    );
  }

  updateCurrentUser(user: Usuario) {
    if (user.id === this.user()?.id) this.currentUser.set(user);
  }

  logout(message = '') {
    this.accessToken.set(null);
    this.currentUser.set(null);
    this.notice.set(message);
    this.router.navigate(ROUTE_COMMANDS.login);
  }
}
