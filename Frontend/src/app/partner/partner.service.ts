import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map } from 'rxjs';

export interface Partner {
  id: number;
  name: string;
  type: string;
  governorate: string;
  email: string;
  status: string;
  trustScore: number;
}

@Injectable({ providedIn: 'root' })
export class PartnerService {
  private http = inject(HttpClient);

  list() {
    return this.http
      .get<{ content: Partner[] }>('/api/partners?size=100')
      .pipe(map((page) => page.content));
  }

  create(partner: object) {
    return this.http.post<Partner>('/api/partners', partner);
  }

  changeStatus(id: number, status: string, reason?: string) {
    return this.http.patch<Partner>(`/api/partners/${id}/status`, { status, reason });
  }
}
