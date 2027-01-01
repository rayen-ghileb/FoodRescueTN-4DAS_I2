import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import {
  BaseRouteReuseStrategy,
  RouteReuseStrategy,
  provideRouter,
  withRouterConfig,
} from '@angular/router';
import { routes } from './app.routes';
import { Auth } from './core/auth';
import { gatewayInterceptor } from './core/http';

/** Clicking on the current page in the menu loads its data again. */
class AlwaysReload extends BaseRouteReuseStrategy {
  override shouldReuseRoute() {
    return false;
  }
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withRouterConfig({ onSameUrlNavigation: 'reload' })),
    { provide: RouteReuseStrategy, useClass: AlwaysReload },
    provideHttpClient(withInterceptors([gatewayInterceptor])),
    provideAppInitializer(() => inject(Auth).start()),
  ],
};
