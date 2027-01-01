import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface Match {
  id: string;
  offerId: string;
  associationId: string;
  donorPartnerId: string;
  governorate: string;
  quantityKg: number;
  status: string;
}

export interface Pickup {
  id: string;
  matchId: string;
  scheduledAt: string;
  status: string;
}

export interface DriverCandidate {
  driverId: string;
  distanceKm: number;
  latestLocation: { latitude: number; longitude: number };
}

@Injectable({ providedIn: 'root' })
export class MatchingService {
  private http = inject(HttpClient);

  listMatches() {
    return this.http.get<Match[]>('/api/matches');
  }

  createMatch(offerId: string, associationId: string, quantityKg: number) {
    return this.http.post<Match>('/api/matches', { offerId, associationId, quantityKg });
  }

  cancelMatch(id: string) {
    return this.http.patch<Match>(`/api/matches/${id}/cancel`, {});
  }

  listPickups(driverId?: string) {
    return this.http.get<Pickup[]>('/api/pickups', { params: driverId ? { driverId } : {} });
  }

  schedule(matchId: string, scheduledAt: string) {
    return this.http.post<Pickup>('/api/pickups', { matchId, scheduledAt });
  }

  availableDrivers(pickupId: string) {
    return this.http.get<DriverCandidate[]>(`/api/pickups/${pickupId}/drivers`);
  }

  assign(pickupId: string, driverId: string) {
    return this.http.post(`/api/pickups/${pickupId}/assign`, { driverId });
  }

  changeStatus(pickupId: string, status: string) {
    return this.http.patch<Pickup>(`/api/pickups/${pickupId}/status`, { status });
  }
}
