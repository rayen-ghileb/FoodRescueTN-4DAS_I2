import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { Auth, onlyFor } from './core/auth';

/** First page of each role. */
const home = () => {
  const auth = inject(Auth);
  if (auth.is('CITIZEN')) return '/baskets';
  if (auth.is('DRIVER')) return '/pickups';
  if (auth.is('DONOR', 'ASSOCIATION')) return '/offers';
  return '/impact';
};

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: home },
  {
    path: 'offers',
    canActivate: [onlyFor('DONOR', 'ASSOCIATION', 'ADMIN')],
    loadComponent: () => import('./donation/offers').then((m) => m.Offers),
  },
  {
    path: 'matches',
    canActivate: [onlyFor('ASSOCIATION', 'ADMIN')],
    loadComponent: () => import('./matching/matches').then((m) => m.Matches),
  },
  {
    path: 'pickups',
    canActivate: [onlyFor('ASSOCIATION', 'DRIVER', 'ADMIN')],
    loadComponent: () => import('./matching/pickups').then((m) => m.Pickups),
  },
  {
    path: 'driver',
    canActivate: [onlyFor('DRIVER')],
    loadComponent: () => import('./volunteer/driver-profile').then((m) => m.DriverProfile),
  },
  {
    path: 'drivers',
    canActivate: [onlyFor('ADMIN')],
    loadComponent: () => import('./volunteer/drivers').then((m) => m.Drivers),
  },
  {
    path: 'baskets',
    canActivate: [onlyFor('DONOR', 'CITIZEN')],
    loadComponent: () => import('./surprise/baskets').then((m) => m.Baskets),
  },
  {
    path: 'orders',
    canActivate: [onlyFor('DONOR', 'CITIZEN')],
    loadComponent: () => import('./surprise/orders').then((m) => m.Orders),
  },
  {
    path: 'partners',
    canActivate: [onlyFor('DONOR', 'ASSOCIATION', 'ADMIN')],
    loadComponent: () => import('./partner/partners').then((m) => m.Partners),
  },
  {
    path: 'users',
    canActivate: [onlyFor('ADMIN')],
    loadComponent: () => import('./user/users').then((m) => m.Users),
  },
  { path: 'impact', loadComponent: () => import('./impact/dashboard').then((m) => m.Dashboard) },
  { path: 'profile', loadComponent: () => import('./user/profile').then((m) => m.Profile) },
  { path: '**', redirectTo: '' },
];
