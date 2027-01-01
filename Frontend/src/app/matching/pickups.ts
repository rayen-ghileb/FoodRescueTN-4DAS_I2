import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Auth } from '../core/auth';
import { Messages } from '../core/messages';
import { VolunteerService } from '../volunteer/volunteer.service';
import { DriverMap } from './driver-map';
import { DriverCandidate, MatchingService, Pickup } from './matching.service';

@Component({
  selector: 'app-pickups',
  imports: [DatePipe, DecimalPipe, DriverMap],
  templateUrl: './pickups.html',
})
export class Pickups {
  protected auth = inject(Auth);
  private service = inject(MatchingService);
  private volunteer = inject(VolunteerService);
  private messages = inject(Messages);

  protected pickups = signal<Pickup[]>([]);
  protected selected = signal<Pickup | null>(null);
  protected drivers = signal<DriverCandidate[]>([]);

  constructor() {
    this.load();
  }

  private load() {
    if (!this.auth.is('DRIVER')) {
      this.service.listPickups().subscribe((pickups) => this.show(pickups));
      return;
    }
    this.volunteer.myProfile().subscribe({
      next: (profile) =>
        this.service.listPickups(profile.id).subscribe((pickups) => this.show(pickups)),
      error: () => this.messages.success('Create your driver profile first.'),
    });
  }

  private show(pickups: Pickup[]) {
    this.pickups.set(pickups.sort((a, b) => b.scheduledAt.localeCompare(a.scheduledAt)));
  }

  protected chooseDriver(pickup: Pickup) {
    this.selected.set(pickup);
    this.drivers.set([]);
    this.service.availableDrivers(pickup.id).subscribe((drivers) => this.drivers.set(drivers));
  }

  protected assign(driver: DriverCandidate) {
    this.service.assign(this.selected()!.id, driver.driverId).subscribe(() => {
      this.messages.success('Driver assigned.');
      this.selected.set(null);
      this.load();
    });
  }

  protected changeStatus(pickup: Pickup, status: string) {
    this.service.changeStatus(pickup.id, status).subscribe(() => {
      this.messages.success(status === 'DELIVERED' ? 'Delivered, thank you!' : 'Status updated.');
      this.load();
    });
  }
}
