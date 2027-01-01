import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface Basket {
  id: string;
  name: string;
  price: number;
  weightKg: number;
  quantityAvailable: number;
  governorate: string;
  status: string;
}

export interface Order {
  id: string;
  basketName: string;
  quantity: number;
  totalPrice: number;
  status: string;
  pickupCode: string | null;
}

@Injectable({ providedIn: 'root' })
export class SurpriseService {
  private http = inject(HttpClient);
  private url = '/api/surprise-baskets';

  baskets(governorate: string) {
    return this.http.get<Basket[]>(this.url, { params: governorate ? { governorate } : {} });
  }

  createBasket(basket: object) {
    return this.http.post<Basket>(this.url, basket);
  }

  cancelBasket(id: string) {
    return this.http.post<Basket>(`${this.url}/${id}/cancel`, {});
  }

  orders() {
    return this.http.get<Order[]>(`${this.url}/orders`);
  }

  order(basketId: string, quantity: number) {
    return this.http.post<Order>(`${this.url}/orders`, { basketId, quantity });
  }

  pay(id: string) {
    return this.http.post<Order>(`${this.url}/orders/${id}/pay`, {});
  }

  cancelOrder(id: string) {
    return this.http.post<Order>(`${this.url}/orders/${id}/cancel`, {});
  }

  collect(id: string, code: string) {
    return this.http.post<Order>(`${this.url}/orders/${id}/collect`, { code });
  }
}
