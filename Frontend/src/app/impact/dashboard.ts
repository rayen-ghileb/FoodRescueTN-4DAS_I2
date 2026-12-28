import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Auth } from '../core/auth';
import { inHours } from '../core/form-values';
import { BarChart } from './bar-chart';
import {
  Donor,
  Forecast,
  GovernorateTotals,
  ImpactService,
  Report,
  Summary,
} from './impact.service';

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule, DatePipe, DecimalPipe, BarChart],
  templateUrl: './dashboard.html',
})
export class Dashboard {
  protected auth = inject(Auth);
  private service = inject(ImpactService);

  protected summary = signal<Summary | null>(null);
  protected governorates = signal<GovernorateTotals[]>([]);
  protected donors = signal<Donor[]>([]);
  protected reports = signal<Report[]>([]);
  protected forecast = signal<Forecast | null>(null);
  protected month = inHours(0).slice(0, 7);

  protected monthNames = computed(() => this.summary()?.months.map((month) => month.period) ?? []);
  protected monthValues = computed(
    () => this.summary()?.months.map((month) => month.savedKg) ?? [],
  );
  protected governorateNames = computed(() => this.governorates().map((row) => row.governorate));
  protected governorateValues = computed(() => this.governorates().map((row) => row.savedKg));

  constructor() {
    this.load();
  }

  protected load() {
    this.service.summary().subscribe((summary) => this.summary.set(summary));
    this.service.governorates().subscribe((rows) => this.governorates.set(rows));
    if (this.auth.is('ADMIN', 'DONOR'))
      this.service.leaderboard().subscribe((donors) => this.donors.set(donors));
    if (this.auth.is('ADMIN')) this.loadReports();
  }

  private loadReports() {
    this.service.reports().subscribe((reports) => this.reports.set(reports));
  }

  protected createReport() {
    this.service.createReport(this.month).subscribe(() => this.loadReports());
  }

  protected computeForecast() {
    this.service.forecast(this.month).subscribe((forecast) => this.forecast.set(forecast));
  }

  protected download(report: Report) {
    this.service.download(report).subscribe((file) => {
      const link = document.createElement('a');
      link.href = URL.createObjectURL(file);
      link.download = `impact-${report.period}.csv`;
      link.click();
      URL.revokeObjectURL(link.href);
    });
  }
}
