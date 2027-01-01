import { Component, inject, signal } from '@angular/core';
import { Driver, VolunteerService } from './volunteer.service';

@Component({
  selector: 'app-drivers',
  templateUrl: './drivers.html',
})
export class Drivers {
  private service = inject(VolunteerService);
  protected drivers = signal<Driver[]>([]);

  constructor() {
    this.load();
  }

  private load() {
    this.service.listAll().subscribe((drivers) => this.drivers.set(drivers));
  }

  protected decide(driver: Driver, status: string) {
    this.service.verify(driver.id, status).subscribe(() => this.load());
  }
}
