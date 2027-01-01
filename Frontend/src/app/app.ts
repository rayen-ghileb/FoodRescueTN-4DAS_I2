import { Component, inject } from '@angular/core';
import {
  NavigationStart,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { Auth, Role } from './core/auth';
import { Messages } from './core/messages';

interface Link {
  path: string;
  label: string;
  roles: Role[];
}

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
})
export class App {
  protected auth = inject(Auth);
  protected messages = inject(Messages);

  private links: Link[] = [
    { path: '/offers', label: 'Offers', roles: ['DONOR', 'ASSOCIATION', 'ADMIN'] },
    { path: '/matches', label: 'Matches', roles: ['ASSOCIATION', 'ADMIN'] },
    { path: '/pickups', label: 'Pickups', roles: ['ASSOCIATION', 'DRIVER', 'ADMIN'] },
    { path: '/driver', label: 'My driver profile', roles: ['DRIVER'] },
    { path: '/baskets', label: 'Baskets', roles: ['DONOR', 'CITIZEN'] },
    { path: '/orders', label: 'Orders', roles: ['DONOR', 'CITIZEN'] },
    { path: '/partners', label: 'Partners', roles: ['DONOR', 'ASSOCIATION', 'ADMIN'] },
    { path: '/drivers', label: 'Drivers', roles: ['ADMIN'] },
    { path: '/users', label: 'Users', roles: ['ADMIN'] },
    {
      path: '/impact',
      label: 'Impact',
      roles: ['DONOR', 'ASSOCIATION', 'DRIVER', 'CITIZEN', 'ADMIN'],
    },
    {
      path: '/profile',
      label: 'Profile',
      roles: ['DONOR', 'ASSOCIATION', 'DRIVER', 'CITIZEN', 'ADMIN'],
    },
  ];
  protected menu = this.links.filter((link) => this.auth.is(...link.roles));

  constructor() {
    inject(Router).events.subscribe((event) => {
      if (event instanceof NavigationStart) this.messages.clear();
    });
  }
}
