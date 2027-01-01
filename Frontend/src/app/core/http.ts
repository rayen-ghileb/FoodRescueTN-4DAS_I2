import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { ALLOW_404 } from './allow-404';
import { Auth } from './auth';
import { Messages } from './messages';
import { GATEWAY } from './settings';

/** Adds the Gateway address and the Keycloak token, and shows the errors. */
export const gatewayInterceptor: HttpInterceptorFn = (request, next) => {
  const messages = inject(Messages);
  return from(inject(Auth).token()).pipe(
    switchMap((token) =>
      next(
        request.clone({
          url: GATEWAY + request.url,
          setHeaders: { Authorization: `Bearer ${token}` },
        }),
      ),
    ),
    catchError((error: HttpErrorResponse) => {
      if (!(error.status === 404 && request.context.get(ALLOW_404))) messages.failure(error);
      return throwError(() => error);
    }),
  );
};
