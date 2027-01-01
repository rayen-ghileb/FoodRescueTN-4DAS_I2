import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { inHours } from '../core/form-values';
import { Messages } from '../core/messages';
import { Driver, Slot, Vehicle, VolunteerService } from './volunteer.service';

@Component({
  selector: 'app-driver-profile',
  imports: [FormsModule, DatePipe],
  templateUrl: './driver-profile.html',
})
export class DriverProfile {
  private service = inject(VolunteerService);
  private messages = inject(Messages);

  protected loaded = signal(false);
  protected driver = signal<Driver | null>(null);
  protected vehicles = signal<Vehicle[]>([]);
  protected slots = signal<Slot[]>([]);

  protected maxTravelKm = 25;
  protected vehicle = { type: 'VAN', capacityKg: 300 };
  protected from = inHours(0);
  protected to = inHours(48);
  protected location = { latitude: 36.8065, longitude: 10.1815 };

  constructor() {
    // 404: the driver has no profile yet, the page shows the creation form
    this.service
      .myProfile()
      .subscribe({ next: (driver) => this.open(driver), error: () => this.loaded.set(true) });
  }

  private open(driver: Driver) {
    this.driver.set(driver);
    this.service.vehicles().subscribe((vehicles) => this.vehicles.set(vehicles));
    this.service.slots().subscribe((slots) => this.slots.set(slots));
  }

  protected create() {
    this.service.createProfile(this.maxTravelKm).subscribe((driver) => this.open(driver));
  }

  protected addVehicle() {
    this.service
      .addVehicle(this.vehicle.type, this.vehicle.capacityKg)
      .subscribe((vehicle) => this.vehicles.update((vehicles) => [...vehicles, vehicle]));
  }

  protected saveAvailability() {
    this.service
      .setAvailability(new Date(this.from).toISOString(), new Date(this.to).toISOString())
      .subscribe((slots) => {
        this.slots.set(slots);
        this.messages.success('Availability saved.');
      });
  }

  protected sendLocation() {
    this.service
      .sendLocation(this.location.latitude, this.location.longitude)
      .subscribe(() => this.messages.success('Position sent.'));
  }
}
