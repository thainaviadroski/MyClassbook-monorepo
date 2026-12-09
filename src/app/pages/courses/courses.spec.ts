import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { CourseService } from '../../services';
import { CourseWithDisciplines, Discipline } from '../../shared/models';
import { CoursesStore } from './courses.store';
import { Courses } from './courses';

describe('Courses list', () => {
  let fixture: ComponentFixture<Courses>;
  let page: HTMLElement;
  let service: jasmine.SpyObj<CourseService>;

  const courses: CourseWithDisciplines[] = Array.from({ length: 12 }, (_, index) => {
    const id = index + 1;
    const course = id === 12 ? 'Álgebra' : `Curso ${String(id).padStart(2, '0')}`;
    const university = id <= 5 ? 'Universidade São Paulo' : 'Universidade Federal';
    const created = '2026-01-01T09:00:00Z';
    const disciplines: Discipline[] = id % 2 === 0
      ? [{
          id, discipline: 'Cálculo', courseId: id, course, codClass: 'CAL', academicTerm: '2026/1', created,
          duration: 'SEMESTER', recoveryGrade: 10, gradeDistributions: [],
        }]
      : [];
    return { id, course, university, createBy: 'Maria', created, disciplines };
  });

  beforeEach(async () => {
    service = jasmine.createSpyObj<CourseService>('CourseService', ['findAll']);
    service.findAll.and.returnValue(of(courses));
    await TestBed.configureTestingModule({
      imports: [Courses],
      providers: [provideRouter([]), { provide: CourseService, useValue: service }],
    }).compileComponents();
    fixture = TestBed.createComponent(Courses);
    page = fixture.nativeElement;
    await render();
  });

  async function render(): Promise<void> {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  function courseNames(): string[] {
    return Array.from(page.querySelectorAll('tbody tr td:first-child a'), (link) => link.textContent.trim());
  }

  async function select(id: string, label: string): Promise<void> {
    const control = page.querySelector<HTMLSelectElement>(`#${id}`)!;
    control.selectedIndex = Array.from(control.options).findIndex((option) => option.text === label);
    control.dispatchEvent(new Event('change'));
    await render();
  }

  it('searches course and university names without accents and combines filters across pages', async () => {
    expect(courseNames().length).toBe(10);
    page.querySelector<HTMLButtonElement>('[aria-label="Próxima página"]')!.click();
    await render();
    expect(courseNames()).toEqual(['Curso 10', 'Curso 11']);

    const search = page.querySelector<HTMLInputElement>('#course-search')!;
    search.value = 'ALGEBRA';
    search.dispatchEvent(new Event('input'));
    await render();
    expect(courseNames()).toEqual(['Álgebra']);

    search.value = 'sao paulo';
    search.dispatchEvent(new Event('input'));
    await render();
    expect(courseNames().length).toBe(5);

    await select('course-disciplines-filter', 'Com disciplinas');
    expect(courseNames()).toEqual(['Curso 02', 'Curso 04']);
    await select('course-university-filter', 'Universidade Federal');
    expect(courseNames()).toEqual([]);
    page.querySelector<HTMLButtonElement>('tbody button')!.click();
    await render();
    expect(search.value).toBe('');
    expect(courseNames().length).toBe(10);
  });

  it('sorts before paginating, changes page size and clamps the page after a reload', async () => {
    await select('course-sort', 'Curso (Z–A)');
    expect(courseNames()[0]).toBe('Curso 11');

    const next = () => page.querySelector<HTMLButtonElement>('[aria-label="Próxima página"]')!;
    next().click();
    await render();
    expect(courseNames()).toEqual(['Curso 01', 'Álgebra']);
    expect(next().disabled).toBeTrue();

    await select('course-page-size', '25');
    expect(courseNames().length).toBe(12);
    expect(courseNames()[0]).toBe('Curso 11');

    await select('course-page-size', '10');
    next().click();
    await render();
    service.findAll.and.returnValue(of(courses.slice(0, 4)));
    fixture.debugElement.injector.get(CoursesStore).load();
    await render();
    expect(courseNames()).toEqual(['Curso 04', 'Curso 03', 'Curso 02', 'Curso 01']);
  });
});
