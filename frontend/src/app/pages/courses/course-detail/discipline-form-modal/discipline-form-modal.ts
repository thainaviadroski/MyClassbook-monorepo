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
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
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
import { apiErrorMessage } from '../../../../services/api-error-message';
import {
  Course,
  DISCIPLINE_DURATION_LABELS,
  Discipline,
  DisciplineCreateRequest,
  DisciplineDuration,
  DisciplineUpdateRequest,
  GRADE_PERIOD_LABELS,
  GradeDistributionRequest,
  GradePeriodType,
} from '../../../../shared/models';
import { notBlank } from '../../../../shared/validators/not-blank.validator';
import { CourseDetail } from '../course-detail';

const PERIOD_COUNTS = { SEMESTER: 2, TRIMESTER: 3, BIMONTHLY: 4 } as const;
const DEFAULT_LIMITS = { finalGrade: 10, examGrade: 6, academicWorksGrade: 4 };

/** Year and term 1 or 2, e.g. "2026/2" (API pattern `^\d{4}/[12]$`; spaces are trimmed). */
const ACADEMIC_TERM_PATTERN = /^\s*\d{4}\/[12]\s*$/;

/** Grades are required by the API, from 0 to 10, with at most 2 decimal places. */
const GRADE_VALIDATORS = [
  Validators.required,
  Validators.min(0),
  Validators.max(10),
  (control: AbstractControl<number | null>): ValidationErrors | null => {
    const value = control.value;
    if (value === null || value === undefined) return null;
    return Math.abs(value * 100 - Math.round(value * 100)) < 1e-9 ? null : { decimals: true };
  },
];

/** Rounds a (validated, non-empty) grade to 2 decimals. */
function toGrade(value: number | null): number {
  return Math.round(Number(value) * 100) / 100;
}

/**
 * Create/edit modal for a discipline. Rendered by the child routes
 * `/courses/:id/disciplines/new` and `/courses/:id/disciplines/:disciplineId/edit`
 * inside `CourseDetail`'s <router-outlet>, so it can inject that page to
 * refresh its list after a save.
 *
 * Fields follow the API (DisciplinesCreateRequest): `discipline` (≤255), `codClass` (≤10),
 * `courseId`, `academicTerm`, duration, recovery limit and grade limits per period.
 * On edit, only the changed fields are sent (PATCH).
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
  protected readonly original = signal<Discipline | null>(null);
  protected readonly durationLabels = DISCIPLINE_DURATION_LABELS;
  protected readonly periodLabels = GRADE_PERIOD_LABELS;
  protected readonly annualPeriodTypes = ['SEMESTER', 'TRIMESTER', 'BIMONTHLY'] as const;

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly form = this.fb.group({
    discipline: ['', [notBlank, Validators.maxLength(255)]],
    codClass: ['', [notBlank, Validators.maxLength(10)]],
    courseId: [0, [Validators.required, Validators.min(1)]],
    academicTerm: ['', [notBlank, Validators.pattern(ACADEMIC_TERM_PATTERN)]],
    duration: this.fb.control<DisciplineDuration>('SEMESTER'),
    recoveryGrade: this.fb.control<number | null>(10, GRADE_VALIDATORS),
    periodType: this.fb.control<GradePeriodType>('BIMONTHLY'),
    periods: this.fb.array([this.periodForm(), this.periodForm()]),
  });

  /** Grade fields, in the order they appear in the form. */
  protected readonly gradeFields = [
    { name: 'examGrade', label: 'Peso da prova' },
    { name: 'academicWorksGrade', label: 'Máximo dos trabalhos' },
    { name: 'finalGrade', label: 'Máximo do período' },
  ] as const;

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());

    this.form.controls.duration.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.resizePeriods());
    this.form.controls.periodType.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.resizePeriods());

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
      this.original.set(null);
      this.movingCourse.set(false);
      this.loading.set(id !== undefined);
      // New disciplines start in the course of the current page.
      this.form.reset({
        discipline: '',
        codClass: '',
        courseId: Number(this.page.id()),
        academicTerm: '',
      }, { emitEvent: false });
      this.resetPeriods([]);

      if (id === undefined) return;

      const sub = this.disciplineService.findById(Number(id)).subscribe({
        next: (discipline) => {
          this.original.set(discipline);
          this.form.reset({
            discipline: discipline.discipline,
            codClass: discipline.codClass,
            courseId: discipline.courseId,
            academicTerm: discipline.academicTerm ?? '',
            duration: discipline.duration,
            recoveryGrade: discipline.recoveryGrade,
            periodType: discipline.gradeDistributions[0]?.periodType ?? 'BIMONTHLY',
          }, { emitEvent: false });
          this.resetPeriods(discipline.gradeDistributions);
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
    const { duration, periodType } = value;
    const recoveryGrade = toGrade(value.recoveryGrade);
    const gradeDistributions: GradeDistributionRequest[] = value.periods.map((limits, index) => ({
      periodType,
      period: index + 1,
      finalGrade: toGrade(limits.finalGrade),
      examGrade: toGrade(limits.examGrade),
      academicWorksGrade: toGrade(limits.academicWorksGrade),
    }));

    let request$: Observable<Discipline>;
    if (!this.isEdit()) {
      const request: DisciplineCreateRequest = {
        discipline,
        courseId,
        codClass,
        academicTerm,
        duration,
        recoveryGrade,
        gradeDistributions,
      };
      request$ = this.disciplineService.create(request);
    } else {
      const original = this.original();
      if (!original || original.id !== Number(this.disciplineId())) return;

      // PATCH: only what changed. The API rejects empty strings on update.
      const changes: DisciplineUpdateRequest = {};
      if (discipline !== original.discipline) changes.discipline = discipline;
      if (codClass !== original.codClass) changes.codClass = codClass;
      if (courseId !== original.courseId) changes.courseId = courseId;
      if (academicTerm !== original.academicTerm) changes.academicTerm = academicTerm;
      if (duration !== original.duration) changes.duration = duration;
      if (recoveryGrade !== original.recoveryGrade) changes.recoveryGrade = recoveryGrade;
      const previous = original.gradeDistributions;
      if (gradeDistributions.length !== previous.length || gradeDistributions.some((period) => {
        const before = previous.find((item) => item.period === period.period);
        return !before || before.periodType !== period.periodType || before.finalGrade !== period.finalGrade ||
          before.examGrade !== period.examGrade || before.academicWorksGrade !== period.academicWorksGrade;
      })) changes.gradeDistributions = gradeDistributions;

      if (Object.keys(changes).length === 0) {
        this.close();
        return;
      }
      request$ = this.disciplineService.update(original.id, changes);
    }

    this.saving.set(true);
    this.error.set(null);
    request$.subscribe({
      next: () => {
        this.saving.set(false);
        this.page.reloadDisciplines();
        this.close();
      },
      error: (error: unknown) => {
        this.saving.set(false);
        this.error.set(`Não foi possível salvar a disciplina. ${apiErrorMessage(error) ?? 'Tente novamente.'}`);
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
    const original = this.original();
    this.movingCourse.set(
      original !== null && Number(this.form.controls.courseId.value) !== original.courseId,
    );
  }

  private periodForm(limits = DEFAULT_LIMITS) {
    return this.fb.group({
      finalGrade: this.fb.control<number | null>(limits.finalGrade, GRADE_VALIDATORS),
      examGrade: this.fb.control<number | null>(limits.examGrade, GRADE_VALIDATORS),
      academicWorksGrade: this.fb.control<number | null>(limits.academicWorksGrade, GRADE_VALIDATORS),
    }, {
      validators: (control: AbstractControl): ValidationErrors | null => {
        const { finalGrade, examGrade, academicWorksGrade } = control.value;
        if (finalGrade == null || examGrade == null || academicWorksGrade == null) return null;
        return toGrade(examGrade + academicWorksGrade) > finalGrade ? { exceedsPeriodLimit: true } : null;
      },
    });
  }

  private resetPeriods(distributions: GradeDistributionRequest[]): void {
    const periods = this.form.controls.periods;
    periods.clear();
    for (const distribution of [...distributions].sort((a, b) => a.period - b.period)) {
      periods.push(this.periodForm(distribution));
    }
    this.resizePeriods();
  }

  private resizePeriods(): void {
    const { duration, periodType, periods } = this.form.controls;
    const semester = duration.value === 'SEMESTER';
    if (semester) periodType.setValue('BIMONTHLY', { emitEvent: false });
    const count = semester ? 2 : PERIOD_COUNTS[periodType.value];
    while (periods.length > count) periods.removeAt(periods.length - 1);
    while (periods.length < count) periods.push(this.periodForm());
  }
}
