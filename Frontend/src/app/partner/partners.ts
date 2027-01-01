import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Auth } from '../core/auth';
import { GOVERNORATES } from '../core/form-values';
import { Messages } from '../core/messages';
import { Partner, PartnerService } from './partner.service';

@Component({
  selector: 'app-partners',
  imports: [FormsModule],
  templateUrl: './partners.html',
})
export class Partners {
  protected auth = inject(Auth);
  private service = inject(PartnerService);
  private messages = inject(Messages);

  protected partners = signal<Partner[]>([]);
  protected governorates = GOVERNORATES;
  protected types = [
    'RESTAURANT',
    'BAKERY',
    'SUPERMARKET',
    'HOTEL',
    'CATERER',
    'FARM',
    'ASSOCIATION',
    'FOOD_BANK',
  ];
  protected form = {
    name: '',
    type: 'BAKERY',
    email: '',
    address: '',
    governorate: 'Tunis',
    registrationNumber: '',
  };

  constructor() {
    this.load();
  }

  private load() {
    this.service.list().subscribe((partners) => this.partners.set(partners));
  }

  protected register() {
    this.service.create(this.form).subscribe(() => {
      this.messages.success('Registered. An administrator must verify it.');
      this.load();
    });
  }

  protected verify(partner: Partner) {
    this.service.changeStatus(partner.id, 'VERIFIED').subscribe(() => this.load());
  }

  protected suspend(partner: Partner) {
    const reason = prompt('Why is this partner suspended?');
    if (reason)
      this.service.changeStatus(partner.id, 'SUSPENDED', reason).subscribe(() => this.load());
  }
}
