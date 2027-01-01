import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Auth } from '../core/auth';
import { inHours } from '../core/form-values';
import { Messages } from '../core/messages';
import { MatchingService } from '../matching/matching.service';
import { Partner, PartnerService } from '../partner/partner.service';
import { DonationService, Offer } from './donation.service';

@Component({
  selector: 'app-offers',
  imports: [FormsModule, DatePipe],
  templateUrl: './offers.html',
})
export class Offers {
  protected auth = inject(Auth);
  private donation = inject(DonationService);
  private matching = inject(MatchingService);
  private messages = inject(Messages);

  protected offers = signal<Offer[]>([]);
  protected partners = signal<Partner[]>([]);

  protected form = {
    donorPartnerId: '',
    name: 'Bread',
    category: 'BAKERY',
    quantity: 40,
    address: 'Rue de la Kasbah, Tunis',
    latitude: 36.7992,
    longitude: 10.1706,
    end: inHours(48),
  };
  protected request = { associationId: '', quantityKg: 10 };

  constructor() {
    this.load();
    inject(PartnerService)
      .list()
      .subscribe((partners) => this.partners.set(partners));
  }

  protected get donors() {
    return this.partners().filter(
      (partner) => partner.type !== 'ASSOCIATION' && partner.type !== 'FOOD_BANK',
    );
  }

  protected get associations() {
    return this.partners().filter(
      (partner) => partner.type === 'ASSOCIATION' || partner.type === 'FOOD_BANK',
    );
  }

  protected partnerName(id: string) {
    return this.partners().find((partner) => String(partner.id) === id)?.name ?? id;
  }

  private load() {
    this.donation.list().subscribe((offers) => this.offers.set(offers.reverse()));
  }

  protected publish() {
    const { donorPartnerId, name, category, quantity, address, latitude, longitude, end } =
      this.form;
    const endsAt = new Date(end).toISOString();
    this.donation
      .create({
        donorPartnerId,
        pickupWindowStart: new Date().toISOString(),
        pickupWindowEnd: endsAt,
        pickupLocation: { address, latitude, longitude },
        items: [{ name, category, quantity, unit: 'kg', expiresAt: endsAt }],
      })
      .subscribe(() => {
        this.messages.success('Offer published.');
        this.load();
      });
  }

  protected cancel(offer: Offer) {
    this.donation.cancel(offer.id).subscribe(() => this.load());
  }

  protected ask(offer: Offer) {
    this.matching
      .createMatch(offer.id, this.request.associationId, this.request.quantityKg)
      .subscribe(() => {
        this.messages.success(
          `${this.request.quantityKg} kg reserved. Plan the pickup in "Matches".`,
        );
        this.load();
      });
  }
}
