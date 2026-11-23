import { InjectionToken } from '@angular/core';

/** Base URL of the MyClassBook API (override in app.config providers if needed). */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => 'http://localhost:8080/api/v1',
});
