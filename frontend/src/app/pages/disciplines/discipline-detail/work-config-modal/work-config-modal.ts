import { DecimalPipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, concatMap, from, map, of, tap, toArray } from 'rxjs';

import { GradeService } from '../../../../services';
import { apiErrorMessage } from '../../../../services/api-error-message';
import { FORMULA_MAX_LENGTH, FormulaVariables, evaluateFormula, formulaError } from '../../../../shared/formula/grade-formula';
import { CompositionConfig, CompositionOutcome, Grade, GradeUpdateRequest } from '../../../../shared/models';
import {
  WORK_SCORE_MAX,
  calculateWorkGrade,
  compositionInput,
  isZeroedOutcome,
  outcomeLabel,
} from '../../../../shared/work-grade/work-grade';
import {
  WorkConfigFields,
  readWorkConfig,
  workConfigError,
  workConfigForm,
  workConfigValue,
} from '../work-config-fields/work-config-fields';

/** Tolerance for floating-point sums. */
const EPSILON = 1e-9;

export interface WorkConfigEntry {
  grade: Grade;
  studentName: string;
  /** Points of the student's other works in the period, to check the works limit. */
  otherWorks: number;
}

/** A written + presentation work column, as the settings modal edits it. */
export interface WorkConfigTarget {
  label: string;
  /** Settings of its most recent grade. */
  config: CompositionConfig;
  formula: string | null;
  /** Its grades don't all share the same settings. */
  mismatch: boolean;
  /** Its grades in the selected period. Empty for a column that only exists on the page so far. */
  entries: WorkConfigEntry[];
  /** Formula variables of the period, besides grade. */
  variables: Omit<FormulaVariables, 'grade'>;
}

export interface WorkConfigChange {
  config: CompositionConfig;
  formula: string | null;
}

interface BatchResult {
  studentName: string;
  ok: boolean;
  message: string | null;
}

/**
 * Edits the settings (weights, required parts, missing-part policy, zero rule) and the formula of a
 * written + presentation work, previews the new grade of every student, then PATCHes the grades one
 * at a time: the API checks the period limit against the other grades, so they are not sent in parallel.
 * There is no transaction: a grade the API refuses keeps its previous settings.
 */
@Component({
  selector: 'app-work-config-modal',
  imports: [DecimalPipe, ReactiveFormsModule, WorkConfigFields],
  templateUrl: './work-config-modal.html',
})
export class WorkConfigModal implements OnInit {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly gradeService = inject(GradeService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly target = input.required<WorkConfigTarget>();
  readonly closed = output<void>();
  /** The grades were sent: the page reloads them. */
  readonly applied = output<void>();
  /** New settings of a column without grades yet (nothing was sent). */
  readonly changed = output<WorkConfigChange>();

  protected readonly form = this.fb.group({
    work: workConfigForm(this.fb),
    formula: ['', Validators.maxLength(FORMULA_MAX_LENGTH)],
  });
  protected readonly formulaMaxLength = FORMULA_MAX_LENGTH;
  private readonly value = signal(this.form.getRawValue());

  protected readonly running = signal(false);
  /** Grades answered so far by the API, while the batch runs. */
  protected readonly progress = signal(0);
  protected readonly results = signal<BatchResult[] | null>(null);
  protected readonly failures = computed(() => (this.results() ?? []).filter((result) => !result.ok));

  protected readonly config = computed(() => readWorkConfig(this.value().work));
  private readonly configIssue = computed(() => workConfigError(this.value().work));
  protected readonly formulaText = computed(() => this.value().formula.trim());
  protected readonly formulaIssue = computed(() => {
    const formula = this.formulaText();
    const error = formula ? formulaError(formula, this.variables(WORK_SCORE_MAX)) : null;
    return error ? `Fórmula inválida. ${error}` : null;
  });

  /** Current → new grade of each student, with the new settings and formula. */
  protected readonly preview = computed(() => {
    if (this.configIssue()) return [];
    const config = this.config();
    const formula = this.formulaIssue() ? null : this.formulaText() || null;
    const worksMax = this.target().variables.academicWorksGrade;
    return this.target().entries.map(({ grade, studentName, otherWorks }) => {
      const [written, presentation] = this.scores(grade);
      const result = calculateWorkGrade(compositionInput(config, written, presentation));
      const points = formula ? this.points(formula, result.finalScore) : result.finalScore;
      const available = Math.max(0, worksMax - otherWorks);
      return {
        id: grade.id,
        studentName,
        written,
        presentation,
        current: grade.grade,
        next: result.finalScore,
        outcome: result.outcome,
        points: formula ? points : null,
        exceeds: points != null && points > available + EPSILON,
        available,
      };
    });
  });
  protected readonly exceeding = computed(() => this.preview().filter((row) => row.exceeds).length);

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal?.());
    this.form.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.value.set(this.form.getRawValue()));
  }

  ngOnInit(): void {
    const { config, formula } = this.target();
    this.form.reset({ work: workConfigValue(config), formula: formula ?? '' });
  }

  protected confirm(): void {
    if (this.form.invalid || this.formulaIssue() || this.running() || this.results()) return;
    const config = this.config();
    const formula = this.formulaText();
    const entries = this.target().entries;
    if (entries.length === 0) {
      this.changed.emit({ config, formula: formula || null });
      return;
    }

    this.running.set(true);
    this.progress.set(0);
    from(entries).pipe(
      concatMap(({ grade, studentName }) => {
        const [written, presentation] = this.scores(grade);
        const body: GradeUpdateRequest = { composition: compositionInput(config, written, presentation) };
        // "" removes the formula.
        if (formula !== (grade.formula ?? '')) body.formula = formula;
        return this.gradeService.update(grade.id, body).pipe(
          map((): BatchResult => ({ studentName, ok: true, message: null })),
          catchError((error: unknown) => of<BatchResult>({
            studentName,
            ok: false,
            message: apiErrorMessage(error) ?? 'Tente novamente.',
          })),
          tap(() => this.progress.update((count) => count + 1)),
        );
      }),
      toArray(),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((results) => {
      this.running.set(false);
      this.results.set(results);
      this.applied.emit();
    });
  }

  protected close(): void {
    if (!this.running()) this.closed.emit();
  }

  /** ESC key: the page owns closing (and it waits for the batch). */
  protected onCancel(event: Event): void {
    event.preventDefault();
    this.close();
  }

  /** Click on the backdrop (the <dialog> itself, outside its content box). */
  protected onDialogClick(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement) this.close();
  }

  protected outcomeText(outcome: CompositionOutcome): string {
    return outcomeLabel(outcome);
  }

  protected zeroed(outcome: CompositionOutcome): boolean {
    return isZeroedOutcome(outcome);
  }

  /** Scores of a grade. A grade typed directly (no composition) becomes its written part. */
  private scores(grade: Grade): [number | null, number | null] {
    return grade.composition
      ? [grade.composition.writtenScore, grade.composition.presentationScore]
      : [grade.grade, null];
  }

  private points(formula: string, grade: number): number | null {
    try {
      return evaluateFormula(formula, this.variables(grade));
    } catch {
      return null;
    }
  }

  private variables(grade: number): FormulaVariables {
    return { ...this.target().variables, grade };
  }
}
