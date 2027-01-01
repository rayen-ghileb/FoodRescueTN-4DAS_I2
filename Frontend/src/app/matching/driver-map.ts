import {
  Component,
  ElementRef,
  OnDestroy,
  afterRenderEffect,
  input,
  viewChild,
} from '@angular/core';
import * as L from 'leaflet';
import { DriverCandidate } from './matching.service';

@Component({
  selector: 'app-driver-map',
  template: '<div #map class="map" aria-label="Position of the drivers"></div>',
})
export class DriverMap implements OnDestroy {
  readonly drivers = input.required<DriverCandidate[]>();
  private container = viewChild.required<ElementRef<HTMLDivElement>>('map');
  private map?: L.Map;

  constructor() {
    afterRenderEffect(() => this.draw(this.drivers()));
  }

  private draw(drivers: DriverCandidate[]) {
    this.map?.remove();
    this.map = L.map(this.container().nativeElement);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
    }).addTo(this.map);
    const points = drivers.map((driver) => {
      const point = L.latLng(driver.latestLocation.latitude, driver.latestLocation.longitude);
      L.circleMarker(point, { color: '#2e7d32', radius: 9 })
        .bindPopup(`Driver ${driver.driverId.slice(0, 8)}, ${driver.distanceKm.toFixed(1)} km`)
        .addTo(this.map!);
      return point;
    });
    this.map.fitBounds(L.latLngBounds(points), { maxZoom: 13 });
  }

  ngOnDestroy() {
    this.map?.remove();
  }
}
