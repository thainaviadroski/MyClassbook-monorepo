import { registerLocaleData } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../services/api.config';
import { Disciplines } from './disciplines';

describe('Disciplines', () => {
  let fixture: ComponentFixture<Disciplines>;
  let http: HttpTestingController;

  beforeAll(() => registerLocaleData(localePt, 'pt-BR'));

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Disciplines],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api' },
        { provide: LOCALE_ID, useValue: 'pt-BR' },
      ],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Disciplines);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('lists disciplines from different courses in alphabetical order', () => {
    const page: HTMLElement = fixture.nativeElement;
    expect(page.textContent).toContain('Carregando disciplinas');

    http.expectOne({ method: 'GET', url: '/api/disciplines' }).flush([
      {
        id: 1,
        discipline: 'Physics',
        courseId: 10,
        course: 'Engineering',
        duration: 'ANNUAL',
        created: '2026-11-24T10:30:00',
      },
      { id: 2, discipline: 'Calculus', courseId: 20, course: 'Mathematics', duration: 'SEMESTER' },
    ]);
    fixture.detectChanges();

    const rows = page.querySelectorAll('tbody tr');
    expect(rows.length).toBe(2);
    expect(rows[0].textContent).toContain('Calculus');
    expect(rows[0].querySelector('th a')?.getAttribute('href')).toBe('/disciplines/2');
    expect(rows[0].querySelector('td a')?.getAttribute('href')).toBe('/courses/20');
    expect(rows[1].textContent).toContain('Physics');
    expect(rows[1].textContent).toContain('Anual');
    expect(rows[1].textContent).toContain('24/11/2026');
    expect(rows[1].querySelector('td a')?.getAttribute('href')).toBe('/courses/10');
  });

  it('can retry a failed load and show an empty result', () => {
    const page: HTMLElement = fixture.nativeElement;
    http.expectOne('/api/disciplines').flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Não foi possível carregar as disciplinas.');
    page.querySelector('button')?.click();
    http.expectOne('/api/disciplines').flush([]);
    fixture.detectChanges();

    expect(page.textContent).toContain('Nenhuma disciplina cadastrada.');
    expect(page.querySelector('[role="alert"]')).toBeNull();
  });
});
