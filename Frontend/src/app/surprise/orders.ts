import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { Auth } from '../core/auth';
import { Messages } from '../core/messages';
import { Order, SurpriseService } from './surprise.service';

@Component({
  selector: 'app-orders',
  imports: [DecimalPipe],
  templateUrl: './orders.html',
})
export class Orders {
  protected auth = inject(Auth);
  private service = inject(SurpriseService);
  private messages = inject(Messages);
  protected orders = signal<Order[]>([]);

  constructor() {
    this.load();
  }

  private load() {
    this.service.orders().subscribe((orders) => this.orders.set(orders.reverse()));
  }

  protected pay(order: Order) {
    this.service.pay(order.id).subscribe(() => {
      this.messages.success('Paid (simulation). Show the code at the shop.');
      this.load();
    });
  }

  protected cancel(order: Order) {
    this.service.cancelOrder(order.id).subscribe(() => this.load());
  }

  protected collect(order: Order, code: string) {
    this.service.collect(order.id, code).subscribe(() => {
      this.messages.success('Right code, give the basket.');
      this.load();
    });
  }
}
