import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { inHours } from '../core/form-values';
import { Messages } from '../core/messages';
import { Partner, PartnerService } from '../partner/partner.service';
import { Match, MatchingService } from './matching.service';

@Component({
  selector: 'app-matches',
  imports: [FormsModule],
  templateUrl: './matches.html',
})
export class Matches {
  private service = inject(MatchingService);
  private messages = inject(Messages);

  protected matches = signal<Match[]>([]);
  private partners = signal<Partner[]>([]);
  protected pickupTime = inHours(1);

  constructor() {
    this.load();
    inject(PartnerService)
      .list()
      .subscribe((partners) => this.partners.set(partners));
  }

  private load() {
    this.service.listMatches().subscribe((matches) => this.matches.set(matches));
  }

  protected partnerName(id: string) {
    return this.partners().find((partner) => String(partner.id) === id)?.name ?? id;
  }

  protected schedule(match: Match) {
    this.service.schedule(match.id, this.pickupTime).subscribe(() => {
      this.messages.success('Pickup planned. Choose a driver in "Pickups".');
      this.load();
    });
  }

  protected cancel(match: Match) {
    this.service.cancelMatch(match.id).subscribe(() => {
      this.messages.success('Match cancelled, the food is available again.');
      this.load();
    });
  }
}
