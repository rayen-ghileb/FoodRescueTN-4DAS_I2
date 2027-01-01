import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class Messages {
  readonly current = signal<{ text: string; error: boolean } | null>(null);

  success(text: string) {
    this.current.set({ text, error: false });
  }

  clear() {
    this.current.set(null);
  }

  /** The services answer with Problem Details: "detail" explains the error, "errors" lists the fields. */
  failure(response: HttpErrorResponse) {
    const problem = typeof response.error === 'object' ? response.error : null;
    let text = problem?.detail ?? problem?.message;
    if (response.status === 0) text = 'The server cannot be reached.';
    else if (response.status === 401) text = 'Your session has expired, please log in again.';
    else if (response.status === 403) text = text ?? 'Your account is not allowed to do this.';
    else if (response.status === 503)
      text = text ?? 'This service is not available, try again later.';
    if (problem?.errors) {
      text = Object.entries(problem.errors)
        .map(([field, error]) => `${field}: ${error}`)
        .join(', ');
    }
    this.current.set({
      text: `${text ?? 'Something went wrong.'} (${response.status})`,
      error: true,
    });
  }
}
