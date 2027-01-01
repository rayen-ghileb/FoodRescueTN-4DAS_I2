import { Injectable, inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import Keycloak from 'keycloak-js';
import { KEYCLOAK } from './settings';

export type Role = 'ADMIN' | 'DONOR' | 'ASSOCIATION' | 'DRIVER' | 'CITIZEN';
const ROLES: Role[] = ['ADMIN', 'DONOR', 'ASSOCIATION', 'DRIVER', 'CITIZEN'];

@Injectable({ providedIn: 'root' })
export class Auth {
  private keycloak = new Keycloak({
    url: KEYCLOAK,
    realm: 'foodrescue',
    clientId: 'foodrescue-web',
  });

  /** Called before the application starts: without a session, Keycloak shows its login page. */
  start() {
    return this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
  }

  get username(): string {
    return this.keycloak.tokenParsed?.['preferred_username'] ?? '';
  }

  get role(): Role | undefined {
    return ROLES.find((role) => this.keycloak.hasRealmRole(role));
  }

  is(...roles: Role[]): boolean {
    return roles.some((role) => this.keycloak.hasRealmRole(role));
  }

  /** Renews the token when it expires in less than 30 seconds. */
  async token(): Promise<string> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.keycloak.login();
    }
    return this.keycloak.token ?? '';
  }

  logout() {
    this.keycloak.logout({ redirectUri: window.location.origin + '/' });
  }
}

/** Hides the pages of the other roles. The real check is done by the services (403). */
export const onlyFor =
  (...roles: Role[]): CanActivateFn =>
  () =>
    inject(Auth).is(...roles) || inject(Router).createUrlTree(['/']);
