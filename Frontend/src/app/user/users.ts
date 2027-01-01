import { Component, inject, signal } from '@angular/core';
import { Messages } from '../core/messages';
import { Partner, PartnerService } from '../partner/partner.service';
import { User, UserService } from './user.service';

@Component({
  selector: 'app-users',
  templateUrl: './users.html',
})
export class Users {
  private service = inject(UserService);
  private messages = inject(Messages);
  protected users = signal<User[]>([]);
  protected partners = signal<Partner[]>([]);

  constructor() {
    this.load();
    inject(PartnerService)
      .list()
      .subscribe((partners) => this.partners.set(partners));
  }

  private load() {
    this.service.list().subscribe((users) => this.users.set(users));
  }

  protected link(user: User, partnerId: string) {
    this.service.linkPartner(user.id, Number(partnerId)).subscribe(() => {
      this.messages.success(`${user.fullName} now receives the notifications of this partner.`);
      this.load();
    });
  }
}
