import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../../auth/data-access/auth.service';

export const apiInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/') || request.url === '/api/auth/login' || request.headers.has('Authorization')) {
    return next(request);
  }
  const auth = inject(AuthService);
  const token = auth.token();
  if (!token) return next(request);

  request = request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });

  return next(request).pipe(
    catchError((error) => {
      if (error.status === 401 && auth.token() === token) {
        auth.logout('Tu sesión expiró. Iniciá sesión nuevamente.');
      }
      return throwError(() => error);
    }),
  );
};
