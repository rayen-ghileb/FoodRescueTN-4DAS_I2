import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { Auth } from '../core/auth';
import { GOVERNORATES } from '../core/form-values';
import { Messages } from '../core/messages';
import { DonationService, Offer } from '../donation/donation.service';
import { Basket, SurpriseService } from './surprise.service';

@Component({
  selector: 'app-baskets',
  imports: [FormsModule, DecimalPipe],
  templateUrl: './baskets.html',
})
export class Baskets {
  protected auth = inject(Auth);
  private service = inject(SurpriseService);
  private donation = inject(DonationService);
  private messages = inject(Messages);
  private router = inject(Router);

  protected baskets = signal<Basket[]>([]);
  protected offers = signal<Offer[]>([]);
  protected governorates = GOVERNORATES;
  protected filter = '';
  protected quantity = 1;
  protected form = {
    offerId: '',
    name: 'Evening basket',
    price: 7.5,
    weightKg: 2,
    quantityAvailable: 5,
    governorate: 'Tunis',
  };

  constructor() {
    this.load();
    if (this.auth.is('DONOR')) this.loadOffers();
  }

  protected load() {
    this.service
      .baskets(this.filter)
      .subscribe((baskets) =>
        this.baskets.set(
          this.auth.is('CITIZEN')
            ? baskets.filter((basket) => basket.status === 'AVAILABLE')
            : baskets,
        ),
      );
  }

  private loadOffers() {
    this.donation
      .list()
      .subscribe((offers) =>
        this.offers.set(offers.filter((offer) => offer.status === 'AVAILABLE').reverse()),
      );
  }

  protected create() {
    const offer = this.offers().find((candidate) => candidate.id === this.form.offerId)!;
    this.service.createBasket({ ...this.form, foodItemId: offer.items[0].id }).subscribe(() => {
      this.messages.success('Baskets on sale.');
      this.load();
    });
  }

  protected cancel(basket: Basket) {
    this.service.cancelBasket(basket.id).subscribe(() => this.load());
  }

  protected order(basket: Basket) {
    this.service
      .order(basket.id, this.quantity)
      .subscribe(() => this.router.navigateByUrl('/orders'));
  }
}
