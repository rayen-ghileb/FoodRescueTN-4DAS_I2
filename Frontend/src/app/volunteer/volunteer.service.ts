import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { allow404 } from '../core/allow-404';

export interface Driver {
  id: string;
  userId: string;
  verificationStatus: string;
  maxTravelKm: number;
}

export interface Vehicle {
  id: string;
  type: string;
  capacityKg: number;
  refrigerated: boolean;
  active: boolean;
}

export interface Slot {
  id: string;
  startsAt: string;
  endsAt: string;
  status: string;
}

@Injectable({ providedIn: 'root' })
export class VolunteerService {
  private http = inject(HttpClient);

  myProfile() {
    return this.http.get<Driver>('/api/drivers/me', { context: allow404() });
  }

  createProfile(maxTravelKm: number) {
    return this.http.post<Driver>('/api/drivers', { maxTravelKm });
  }

  vehicles() {
    return this.http.get<Vehicle[]>('/api/drivers/me/vehicles');
  }

  addVehicle(type: string, capacityKg: number) {
    return this.http.post<Vehicle>('/api/drivers/me/vehicles', {
      type,
      capacityKg,
      refrigerated: false,
      active: true,
    });
  }

  slots() {
    return this.http.get<Slot[]>('/api/drivers/me/availability');
  }

  setAvailability(startsAt: string, endsAt: string) {
    return this.http.put<Slot[]>('/api/drivers/me/availability', { slots: [{ startsAt, endsAt }] });
  }

  sendLocation(latitude: number, longitude: number) {
    return this.http.post('/api/drivers/me/location', { latitude, longitude });
  }

  listAll() {
    return this.http.get<Driver[]>('/api/admin/drivers');
  }

  verify(id: string, verificationStatus: string) {
    return this.http.patch<Driver>(`/api/admin/drivers/${id}/verification`, { verificationStatus });
  }
}
