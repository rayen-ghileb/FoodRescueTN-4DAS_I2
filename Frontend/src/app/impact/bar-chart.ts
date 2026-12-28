import {
  Component,
  ElementRef,
  OnDestroy,
  afterRenderEffect,
  input,
  viewChild,
} from '@angular/core';
import { BarController, BarElement, CategoryScale, Chart, LinearScale, Tooltip } from 'chart.js';

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip);

@Component({
  selector: 'app-bar-chart',
  template:
    '<div class="chart"><canvas #canvas role="img" [attr.aria-label]="label()"></canvas></div>',
})
export class BarChart implements OnDestroy {
  readonly label = input.required<string>();
  readonly names = input.required<string[]>();
  readonly values = input.required<number[]>();
  private canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart;

  constructor() {
    afterRenderEffect(() => {
      const data = {
        labels: this.names(),
        datasets: [{ label: this.label(), data: this.values(), backgroundColor: '#2e7d32' }],
      };
      this.chart?.destroy();
      this.chart = new Chart(this.canvas().nativeElement, {
        type: 'bar',
        data,
        options: {
          maintainAspectRatio: false,
          animation: false,
          scales: { y: { beginAtZero: true, title: { display: true, text: 'kg' } } },
        },
      });
    });
  }

  ngOnDestroy() {
    this.chart?.destroy();
  }
}
