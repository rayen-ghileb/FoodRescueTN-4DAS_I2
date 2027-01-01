import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { allow404 } from '../core/allow-404';

export interface User {
  id: number;
  email: string;
  fullName: string;
  phone: string | null;
  role: string;
  partnerId: number | null;
}

export interface Notification {
  id: number;
  title: string;
  message: string;
  createdAt: string;
  read: boolean;
}

@Injectable({ providedIn: 'root' })
export class UserService {
  private http = inject(HttpClient);

  me() {
    return this.http.get<User>('/api/users/me', { context: allow404() });
  }

  createProfile(profile: object) {
    return this.http.post<User>('/api/users', profile);
  }

  updateProfile(profile: object) {
    return this.http.put<User>('/api/users/me', profile);
  }

  list() {
    return this.http.get<User[]>('/api/users');
  }

  linkPartner(userId: number, partnerId: number) {
    return this.http.put<User>(`/api/users/${userId}/partner`, { partnerId });
  }

  notifications() {
    return this.http.get<Notification[]>('/api/notifications');
  }

  markRead(id: number) {
    return this.http.patch<Notification>(`/api/notifications/${id}/read`, {});
  }
}
