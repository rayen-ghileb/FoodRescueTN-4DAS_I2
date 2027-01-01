import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface FoodItem {
  id: string;
  name: string;
  category: string;
  quantityAvailable: number;
  unit: string;
}

export interface Offer {
  id: string;
  donorPartnerId: string;
  pickupWindowEnd: string;
  status: string;
  items: FoodItem[];
  pickupLocation: { address: string; latitude: number; longitude: number };
}

@Injectable({ providedIn: 'root' })
export class DonationService {
  private http = inject(HttpClient);

  list() {
    return this.http.get<Offer[]>('/api/offers');
  }

  create(offer: object) {
    return this.http.post<Offer>('/api/offers', offer);
  }

  cancel(id: string) {
    return this.http.patch<Offer>(`/api/offers/${id}/cancel`, {});
  }
}
