import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { NEVER, of, throwError } from 'rxjs';

import { routes } from '../../../../app.routes';
import { CourseService, DisciplineService } from '../../../../services';

describe('DisciplineFormModal', () => {
  const course = { id: 3, course: 'Matemática', university: 'Universidade' };
  const limits = { finalGrade: 10, examGrade: 6, academicWorksGrade: 4 };
  const schedule = [1, 2].map((period) => ({ id: period, period, periodType: 'BIMONTHLY', ...limits }));
  const discipline = {
    id: 7, discipline: 'Cálculo', codClass: 'T1', academicTerm: '2026/2', courseId: 3,
    duration: 'SEMESTER', recoveryGrade: 10, gradeDistributions: schedule,
  };
  let create: jasmine.Spy;
  let update: jasmine.Spy;
  let findById: jasmine.Spy;
  let harness: RouterTestingHarness;
  let dialog: HTMLDialogElement;

  beforeEach(() => {
    create = jasmine.createSpy('create').and.returnValue(NEVER);
    update = jasmine.createSpy('update').and.returnValue(NEVER);
    findById = jasmine.createSpy('findById').and.returnValue(of(discipline));
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        { provide: CourseService, useValue: { findAll: () => of([course]), findById: () => of(course) } },
        {
          provide: DisciplineService,
          useValue: {
            findAll: () => of([]),
            findById,
            create,
            update,
          },
        },
      ],
    });
  });

  async function open(path: string): Promise<void> {
    harness = await RouterTestingHarness.create(`/courses/3/disciplines/${path}`);
    dialog = harness.routeNativeElement!.querySelector('app-discipline-form-modal dialog')!;
  }

  function fill(selector: string, value: string, eventName = 'input'): void {
    const control = dialog.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
    control.value = value;
    control.dispatchEvent(new Event(eventName));
    harness.detectChanges();
  }

  function submit(): void {
    dialog.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    harness.detectChanges();
  }

  it('blocks saving when the discipline on the edit route fails to load', async () => {
    findById.and.returnValue(throwError(() => new Error('Load failed')));
    await open('7/edit');

    expect(dialog.textContent).toContain('Disciplina não encontrada.');
    expect(dialog.querySelector('#discipline-name')).toBeNull();
    expect(dialog.querySelector<HTMLButtonElement>('button[type="submit"]')!.disabled).toBeTrue();
    submit();
    expect(create).not.toHaveBeenCalled();
  });

  it('creates an annual discipline with three trimesters and validates their limits', async () => {
    await open('new');
    expect(dialog.querySelectorAll('input[id$="-examGrade"]').length).toBe(2);
    fill('#discipline-name', 'Cálculo');
    fill('#discipline-cod-class', 'T1');
    fill('#discipline-academic-term', '2026/2');
    fill('[formControlName="duration"]', 'ANNUAL', 'change');
    fill('[formControlName="periodType"]', 'TRIMESTER', 'change');
    fill('[formControlName="recoveryGrade"]', '8');
    expect(dialog.querySelectorAll('input[id$="-examGrade"]').length).toBe(3);

    fill('#discipline-2-examGrade', '8');
    submit();
    expect(create).not.toHaveBeenCalled();
    expect(dialog.textContent).toContain('deve caber no máximo do período');

    fill('#discipline-2-academicWorksGrade', '2');
    submit();
    expect(create).toHaveBeenCalledOnceWith({
      discipline: 'Cálculo', codClass: 'T1', academicTerm: '2026/2', courseId: 3,
      duration: 'ANNUAL', recoveryGrade: 8,
      gradeDistributions: [
        { period: 1, periodType: 'TRIMESTER', ...limits },
        { period: 2, periodType: 'TRIMESTER', ...limits },
        { period: 3, periodType: 'TRIMESTER', finalGrade: 10, examGrade: 8, academicWorksGrade: 2 },
      ],
    });
  });

  it('omits an unchanged distribution when updating other fields', async () => {
    await open('7/edit');
    fill('[formControlName="recoveryGrade"]', '7.5');
    submit();
    expect(update).toHaveBeenCalledOnceWith(7, { recoveryGrade: 7.5 });
  });

  it('sends the complete distribution without response IDs when a period changes', async () => {
    await open('7/edit');
    fill('#discipline-1-examGrade', '5');
    submit();
    expect(update).toHaveBeenCalledOnceWith(7, {
      gradeDistributions: [
        { period: 1, periodType: 'BIMONTHLY', ...limits },
        { period: 2, periodType: 'BIMONTHLY', ...limits, examGrade: 5 },
      ],
    });
  });
});
