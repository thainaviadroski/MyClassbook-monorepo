import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';

import { Skeleton } from './skeleton';

@Component({
  imports: [Skeleton],
  template: '<app-skeleton class="h-4 w-32" />',
})
class Host {}

describe('Skeleton', () => {
  it('is hidden from assistive tech and keeps the caller classes', () => {
    const fixture = TestBed.createComponent(Host);
    fixture.detectChanges();

    const el: HTMLElement = fixture.nativeElement.querySelector('app-skeleton');
    expect(el.getAttribute('aria-hidden')).toBe('true');
    expect(el.classList).toContain('h-4');
    expect(el.classList).toContain('w-32');
    expect(el.classList).toContain('bg-slate-200');
  });
});
