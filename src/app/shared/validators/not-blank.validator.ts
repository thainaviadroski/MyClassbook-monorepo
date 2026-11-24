import { AbstractControl, ValidationErrors } from '@angular/forms';

/**
 * Like `Validators.required`, but also rejects whitespace-only text.
 * The API trims nothing and its PATCH requests require `minLength: 1`,
 * so forms trim values before sending; a blank value would become "".
 * Reports the error as `required` so templates keep a single message.
 */
export function notBlank(control: AbstractControl<string | null>): ValidationErrors | null {
  const value = control.value;
  return typeof value === 'string' && value.trim().length > 0 ? null : { required: true };
}
