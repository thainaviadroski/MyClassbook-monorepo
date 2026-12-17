import { HttpErrorResponse } from '@angular/common/http';

export function apiErrorMessage(error: unknown): string | null {
  if (!(error instanceof HttpErrorResponse) || typeof error.error !== 'object' || !error.error) return null;
  const body = error.error as { message?: unknown; fields?: unknown };
  if (body.fields && typeof body.fields === 'object') {
    const fields = Object.entries(body.fields).map(([field, reason]) => `${field}: ${reason}`);
    if (fields.length) return fields.join('; ') + '.';
  }
  return typeof body.message === 'string' && body.message && body.message !== 'Validation failed'
    ? body.message
    : null;
}
