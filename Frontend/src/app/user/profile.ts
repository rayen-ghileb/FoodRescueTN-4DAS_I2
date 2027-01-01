import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Messages } from '../core/messages';
import { Notification, User, UserService } from './user.service';

@Component({
  selector: 'app-profile',
  imports: [FormsModule, DatePipe],
  templateUrl: './profile.html',
})
export class Profile {
  private service = inject(UserService);
  private messages = inject(Messages);

  protected loaded = signal(false);
  protected user = signal<User | null>(null);
  protected notifications = signal<Notification[]>([]);
  protected fullName = signal('');
  protected phone = signal('');

  constructor() {
    // 404: first visit, the form creates the profile. It stays disabled until we know.
    this.service
      .me()
      .subscribe({ next: (user) => this.show(user), error: () => this.loaded.set(true) });
    this.loadNotifications();
  }

  private show(user: User) {
    this.loaded.set(true);
    this.user.set(user);
    this.fullName.set(user.fullName);
    this.phone.set(user.phone ?? '');
  }

  private loadNotifications() {
    this.service
      .notifications()
      .subscribe((notifications) => this.notifications.set(notifications));
  }

  protected save() {
    const profile = { fullName: this.fullName(), phone: this.phone() || null };
    const request = this.user()
      ? this.service.updateProfile(profile)
      : this.service.createProfile(profile);
    request.subscribe((user) => {
      this.show(user);
      this.messages.success('Profile saved.');
    });
  }

  protected markRead(notification: Notification) {
    this.service.markRead(notification.id).subscribe(() => this.loadNotifications());
  }
}
