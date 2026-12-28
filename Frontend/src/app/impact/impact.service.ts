import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface Totals {
  savedKg: number;
  mealsEstimated: number;
  co2eAvoidedKg: number;
  operations: number;
}
export interface Summary extends Totals {
  months: (Totals & { period: string })[];
}
export interface GovernorateTotals extends Totals {
  id: string;
  governorate: string;
}
export interface Donor extends Totals {
  rank: number;
  donorPartnerId: string;
  donorName: string | null;
}
export interface Report {
  id: string;
  period: string;
  fileUrl: string;
  createdAt: string;
}
export interface Forecast {
  month: string;
  totalExpectedKg: number;
  items: { governorate: string; expectedDemandKg: number; monthsOfHistory: number }[];
}

@Injectable({ providedIn: 'root' })
export class ImpactService {
  private http = inject(HttpClient);

  summary() {
    return this.http.get<Summary>('/api/impact/summary');
  }

  governorates() {
    return this.http.get<GovernorateTotals[]>('/api/impact/governorates');
  }

  leaderboard() {
    return this.http.get<Donor[]>('/api/impact/leaderboard?limit=5');
  }

  forecast(month: string) {
    return this.http.post<Forecast>('/api/impact/forecast', { month });
  }

  reports() {
    return this.http.get<Report[]>('/api/impact/reports');
  }

  createReport(period: string) {
    return this.http.post<Report>('/api/impact/reports', { period });
  }

  /** A link cannot send the token, so the file is downloaded by the application. */
  download(report: Report) {
    return this.http.get(report.fileUrl, { responseType: 'blob' });
  }
}
