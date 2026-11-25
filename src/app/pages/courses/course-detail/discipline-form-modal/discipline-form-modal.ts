import {
  Component,
  ElementRef,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';

import { Skeleton } from '../../../../components/skeleton/skeleton';
import { CourseService, DisciplineService } from '../../../../services';
import {
  Course,
  Discipline,
  DisciplineCreateRequest,
  DisciplineUpdateRequest,
} from '../../../../shared/models';
import { notBlank } from '../../../../shared/validators/not-blank.validator';
import { CourseDetail } from '../course-detail';

type GradeKey = 'finalGrade' | 'examGrade' | 'academicWorksGrade';

/** Year and term 1 or 2, e.g. "2026/2" (API pattern `^\d{4}/[12]$`; spaces are trimmed). */
const ACADEMIC_TERM_PATTERN = /^\s*\d{4}\/[12]\s*$/;

/** Grades are optional, from 0 to 10, with at most 2 decimal places. */
const GRADE_VALIDATORS = [
  Validators.min(0),
  Validators.max(10),
  (control: AbstractControl<number | null>): ValidationErrors | null => {
    const value = control.value;
    if (value === null || value === undefined) return null;
    return Math.abs(value * 100 - Math.round(value * 100)) < 1e-9 ? null : { decimals: true };
  },
];

/** Empty input -> undefined (not sent); otherwise rounded to 2 decimals. */
function toGrade(value: number | null): number | undefined {
  return value === null || value === undefined || Number.isNaN(value)
    ? undefined
    : Math.round(value * 100) / 100;
}

/**
 * Create/edit modal for a discipline. Rendered by the child routes
 * `/courses/:id/disciplines/new` and `/courses/:id/disciplines/:disciplineId/edit`
 * inside `CourseDetail`'s <router-outlet>, so it can inject that page to
 * refresh its list after a save.
 *
 * Fields follow the API: `discipline` (≤255), `codClass` (≤10) and `courseId`,
 * all required on create. On edit, only the changed fields are sent (PATCH).
 */
@Component({
  selector: 'app-discipline-form-modal',
  imports: [ReactiveFormsModule, Skeleton],
  templateUrl: './discipline-form-modal.html',
})
export class DisciplineFormModal {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly router = inject(Router);
  private readonly courseService = inject(CourseService);
  private readonly disciplineService = inject(DisciplineService);
  private readonly page = inject(CourseDetail);

  /** Route param `:disciplineId` (bound via withComponentInputBinding). Undefined on `/new`. */
  readonly disciplineId = input<string>();

  protected readonly isEdit = computed(() => this.disciplineId() !== undefined);
  protected readonly courses = signal<Course[]>([]);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  /** True when an edit moves the discipline to another course. */
  protected readonly movingCourse = signal(false);

  /** The discipline as loaded, to send only the changed fields on PATCH. */
  private original: Discipline | null = null;

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly form = this.fb.group({
    discipline: ['', [notBlank, Validators.maxLength(255)]],
    codClass: ['', [notBlank, Validators.maxLength(10)]],
    courseId: [0, [Validators.required, Validators.min(1)]],
    academicTerm: ['', [notBlank, Validators.pattern(ACADEMIC_TERM_PATTERN)]],
    finalGrade: this.fb.control<number | null>(null, GRADE_VALIDATORS),
    examGrade: this.fb.control<number | null>(null, GRADE_VALIDATORS),
    academicWorksGrade: this.fb.control<number | null>(null, GRADE_VALIDATORS),
  });

  /** Grade fields, in the order they appear in the form. */
  protected readonly gradeFields = [
    { name: 'examGrade', label: 'Nota da prova' },
    { name: 'academicWorksGrade', label: 'Nota dos trabalhos' },
    { name: 'finalGrade', label: 'Nota final' },
  ] as const;

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());

    // Options for the course select.
    this.courseService.findAll().subscribe({
      next: (courses) =>
        this.courses.set([...courses].sort((a, b) => a.course.localeCompare(b.course))),
      error: () => this.error.set('Não foi possível carregar os cursos.'),
    });

    // (Re)load whenever the discipline changes, e.g. .../1/edit -> .../2/edit.
    effect((onCleanup) => {
      const id = this.disciplineId();
      this.error.set(null);
      this.original = null;
      this.movingCourse.set(false);
      // New disciplines start in the course of the current page.
      this.form.reset({
        discipline: '',
        codClass: '',
        courseId: Number(this.page.id()),
        academicTerm: '',
        finalGrade: null,
        examGrade: null,
        academicWorksGrade: null,
      });

      if (id === undefined) return;

      this.loading.set(true);
      const sub = this.disciplineService.findById(Number(id)).subscribe({
        next: (discipline) => {
          this.original = discipline;
          this.form.reset({
            discipline: discipline.discipline,
            codClass: discipline.codClass,
            courseId: discipline.courseId,
            academicTerm: discipline.academicTerm ?? '',
            finalGrade: discipline.finalGrade ?? null,
            examGrade: discipline.examGrade ?? null,
            academicWorksGrade: discipline.academicWorksGrade ?? null,
          });
          this.loading.set(false);
        },
        error: () => {
          this.error.set('Disciplina não encontrada.');
          this.loading.set(false);
        },
      });
      onCleanup(() => sub.unsubscribe());
    });
  }

  protected save(): void {
    if (this.form.invalid || this.saving() || this.loading()) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    const discipline = value.discipline.trim();
    const codClass = value.codClass.trim();
    const courseId = Number(value.courseId);
    const academicTerm = value.academicTerm.trim();
    const grades = {
      finalGrade: toGrade(value.finalGrade),
      examGrade: toGrade(value.examGrade),
      academicWorksGrade: toGrade(value.academicWorksGrade),
    };

    let request$: Observable<Discipline>;
    if (this.original === null) {
      // Empty grades are left out of the request (they are optional).
      const request: DisciplineCreateRequest = { discipline, courseId, codClass, academicTerm };
      for (const [key, grade] of Object.entries(grades) as [GradeKey, number | undefined][]) {
        if (grade !== undefined) request[key] = grade;
      }
      request$ = this.disciplineService.create(request);
    } else {
      // PATCH: only what changed. The API rejects empty strings on update.
      const original = this.original;
      const changes: DisciplineUpdateRequest = {};
      if (discipline !== original.discipline) changes.discipline = discipline;
      if (codClass !== original.codClass) changes.codClass = codClass;
      if (courseId !== original.courseId) changes.courseId = courseId;
      if (academicTerm !== original.academicTerm) changes.academicTerm = academicTerm;
      // A cleared grade is sent as null.
      for (const [key, grade] of Object.entries(grades) as [GradeKey, number | undefined][]) {
        const next = grade ?? null;
        if (next !== (original[key] ?? null)) changes[key] = next;
      }

      if (Object.keys(changes).length === 0) {
        this.close();
        return;
      }
      request$ = this.disciplineService.update(this.original.id, changes);
    }

    this.saving.set(true);
    this.error.set(null);
    request$.subscribe({
      next: () => {
        this.saving.set(false);
        this.page.reloadDisciplines();
        this.close();
      },
      error: () => {
        this.saving.set(false);
        this.error.set('Não foi possível salvar a disciplina. Tente novamente.');
      },
    });
  }

  protected close(): void {
    // Back to /courses/:id. Navigating destroys this component (and the dialog).
    this.router.navigate(['/courses', this.page.id()]);
  }

  /** ESC key: let the router own closing, so the URL stays in sync. */
  protected onCancel(event: Event): void {
    event.preventDefault();
    this.close();
  }

  /** Click on the backdrop (the <dialog> itself, outside its content box). */
  protected onDialogClick(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement) this.close();
  }

  protected showError(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return control.invalid && control.touched;
  }

  protected onCourseChange(): void {
    this.movingCourse.set(
      this.original !== null && Number(this.form.controls.courseId.value) !== this.original.courseId,
    );
  }
}
