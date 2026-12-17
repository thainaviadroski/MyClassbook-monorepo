import { DatePipe, DecimalPipe } from '@angular/common';
import {
  Component,
  ElementRef,
  LOCALE_ID,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LucideSettings2 } from '@lucide/angular';
import { Observable, Subscription, forkJoin, map, switchMap, tap } from 'rxjs';

import { DragZoneFile } from '../../../components/drag-zone-file/drag-zone-file';
import { Skeleton } from '../../../components/skeleton/skeleton';
import { DisciplineService, GradeService, StudentService } from '../../../services';
import { apiErrorMessage } from '../../../services/api-error-message';
import {
  CompositionConfig,
  DISCIPLINE_DURATION_LABELS,
  Discipline,
  GRADE_PERIOD_LABELS,
  Grade,
  GradeComposition,
  Student,
  StudentFinalGrade,
} from '../../../shared/models';
import {
  FORMULA_MAX_LENGTH,
  FormulaVariables,
  evaluateFormula,
  formulaError,
} from '../../../shared/formula/grade-formula';
import { notBlank } from '../../../shared/validators/not-blank.validator';
import {
  calculateWorkGrade,
  compositionConfig,
  compositionInput,
  configSummary,
  isZeroedOutcome,
  outcomeLabel,
  parseDecimal,
  sameConfig,
  weightPercentages,
  workGradeError,
} from '../../../shared/work-grade/work-grade';
import {
  DEFAULT_WORK_FORMULA,
  WorkConfigFields,
  readWorkConfig,
  workConfigForm,
} from './work-config-fields/work-config-fields';
import { WorkConfigChange, WorkConfigModal, WorkConfigTarget } from './work-config-modal/work-config-modal';

/** Raw exam scores use a scale of 0 to 10. */
const GRADE_SCALE = 10;
/** Tolerance for floating-point sums such as 0.1 + 0.2. */
const EPSILON = 1e-9;
/** Label of the exam column, also sent as the exam grade's description. */
export const EXAM_COLUMN = 'Prova';
/** Key of the exam column. It can't clash with a work column, whose keys come from descriptions. */
const EXAM_KEY = '\u0000exam';
const RECOVERY_KEY = '\u0000recovery';
const RECOVERY_COLUMN: GradebookColumn = { key: RECOVERY_KEY, label: 'Recuperação', kind: 'recovery' };

/**
 * A grade belongs to the exam column when its type is EXAM. Grades created before
 * the API had types fall back to the "Prova" description.
 */
function isExam(grade: Grade): boolean {
  return grade.type
    ? grade.type === 'EXAM'
    : (grade.description ?? '').trim().toLocaleLowerCase() === EXAM_COLUMN.toLocaleLowerCase();
}

export interface GradebookColumn {
  /** Normalized description: trimmed and lower-cased. */
  key: string;
  label: string;
  kind: 'exam' | 'work' | 'recovery';
  /** Formula of a work column, sent with the grades created in it. */
  formula?: string;
  /**
   * Settings of a written + presentation work: a column is one when any of its grades has a
   * composition, and takes the settings of the most recent. Sent with the grades created in it.
   */
  composition?: CompositionConfig;
  /** The column's grades don't all share the same settings. */
  configMismatch?: boolean;
}

/** A work column created on this page that has no grade yet. */
interface NewColumn {
  label: string;
  formula: string | null;
  composition?: CompositionConfig | null;
}

/** Sub-cell of a written + presentation work: the two parts and the calculated grade. */
export type CompositePart = 'written' | 'presentation' | 'grade';

/** Text of the two parts while a written + presentation cell is edited; empty means not done. */
interface CompositeDraft {
  written: string;
  presentation: string;
}

export interface GradebookRow {
  studentId: number;
  studentName: string;
  /** Empty when the student only appears through a grade. */
  ra: string;
  /** Grades per column key. Normally one; older data may hold more. */
  cells: Map<string, Grade[]>;
  worksTotal: number;
  total: number;
}

export interface Gradebook {
  /** The exam column first, then the work columns in the order they were created. */
  columns: GradebookColumn[];
  rows: GradebookRow[];
}

interface CellRef {
  studentId: number;
  columnKey: string;
}

function cellId({ studentId, columnKey }: CellRef): string {
  return `${studentId}|${columnKey}`;
}

/**
 * Points a work adds to its period: the formula's result (the API's weightedGrade) when it has
 * one, the value typed otherwise. weightedGrade is rounded up to 1 decimal, so it is not used
 * for works without a formula.
 */
function workPoints(grade: Grade): number {
  return grade.formula ? grade.weightedGrade : grade.grade;
}

function sum(grades: readonly Grade[] | undefined): number {
  return (grades ?? []).reduce((total, grade) => total + workPoints(grade), 0);
}

/** Rounds to the 2 decimals the API keeps. */
function round2(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

@Component({
  selector: 'app-discipline-detail',
  imports: [
    DatePipe,
    DecimalPipe,
    DragZoneFile,
    LucideSettings2,
    ReactiveFormsModule,
    RouterLink,
    Skeleton,
    WorkConfigFields,
    WorkConfigModal,
  ],
  templateUrl: './discipline-detail.html',
})
export class DisciplineDetail {
  private readonly disciplineService = inject(DisciplineService);
  private readonly gradeService = inject(GradeService);
  private readonly studentService = inject(StudentService);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly locale = inject(LOCALE_ID);
  private readonly collator = new Intl.Collator(this.locale, { sensitivity: 'base' });
  private readonly numberFormat = new Intl.NumberFormat(this.locale, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  private requests = new Subscription();
  private gradebookRequest?: Subscription;
  private finalGradesRequest?: Subscription;
  private gradebookRefreshPending = false;
  private finalGradesRefreshPending = false;
  private readonly pendingEnrollments = new Map<string, Student>();

  private readonly dropZone = viewChild(DragZoneFile);
  private readonly cellInput = viewChild<ElementRef<HTMLInputElement>>('cellInput');
  private readonly writtenInput = viewChild<ElementRef<HTMLInputElement>>('writtenInput');
  private readonly presentationInput = viewChild<ElementRef<HTMLInputElement>>('presentationInput');

  readonly id = input.required<string>();

  protected readonly discipline = signal<Discipline | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);

  /**
   * Students enrolled in this discipline (GET /disciplines/{id}/students).
   * The API rejects grades (422) for students who aren't enrolled.
   */
  protected readonly students = signal<Student[]>([]);
  protected readonly grades = signal<Grade[]>([]);
  protected readonly loadingGradebook = signal(false);
  protected readonly gradebookFailed = signal(false);
  protected readonly durationLabels = DISCIPLINE_DURATION_LABELS;
  protected readonly periodLabels = GRADE_PERIOD_LABELS;
  protected readonly periods = computed(() =>
    [...(this.discipline()?.gradeDistributions ?? [])].sort((a, b) => a.period - b.period),
  );
  protected readonly selectedPeriod = signal<number | null>(null);
  protected readonly finalGrades = signal<ReadonlyMap<number, StudentFinalGrade>>(new Map());
  protected readonly loadingFinalGrades = signal(false);
  protected readonly finalGradesFailed = signal(false);

  /** Work columns created here that have no grade yet (they only live on this page). */
  protected readonly newColumns = signal<ReadonlyMap<number, NewColumn[]>>(new Map());

  /** The cell being edited, its text, and the cells whose save is in flight. */
  protected readonly editing = signal<CellRef | null>(null);
  protected readonly draft = signal('');
  protected readonly savingCells = signal<ReadonlySet<string>>(new Set());
  protected readonly cellError = signal<string | null>(null);
  /** Text of both parts while a written + presentation cell is edited (null otherwise), and the part focused. */
  protected readonly compositeDraft = signal<CompositeDraft | null>(null);
  protected readonly editingPart = signal<Exclude<CompositePart, 'grade'>>('written');

  /** Key of the work column whose settings modal is open. */
  protected readonly configKey = signal<string | null>(null);

  protected readonly action = signal<'column' | 'students' | null>(null);
  protected readonly studentMode = signal<'csv' | 'manual'>('csv');
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);
  protected readonly selectedCsv = signal<File | null>(null);
  protected readonly importedStudents = signal<Student[] | null>(null);
  protected readonly addedStudents = signal<Student[]>([]);
  protected readonly csvTypes = ['.csv'];

  protected readonly columnForm = this.fb.group({
    name: ['', [notBlank, Validators.maxLength(100)]],
    /** Optional formula of the column's grades (see grade-formula.ts). */
    formula: ['', Validators.maxLength(FORMULA_MAX_LENGTH)],
    /** One grade typed per student, or a written part + presentation. */
    entry: this.fb.control<'single' | 'composite'>('single'),
    /** Settings of a written + presentation work; disabled (ignored) for a single grade. */
    work: workConfigForm(this.fb),
  });
  protected readonly formulaMaxLength = FORMULA_MAX_LENGTH;

  protected readonly studentForm = this.fb.group({
    name: ['', [notBlank, Validators.maxLength(255)]],
    ra: ['', [notBlank, Validators.maxLength(20)]],
  });

  private readonly columnName = toSignal(this.columnForm.controls.name.valueChanges, {
    initialValue: '',
  });
  private readonly columnFormula = toSignal(this.columnForm.controls.formula.valueChanges, {
    initialValue: '',
  });

  protected readonly distribution = computed(() =>
    this.periods().find((period) => period.period === this.selectedPeriod()),
  );
  protected readonly examMax = computed(() => this.distribution()?.examGrade ?? 0);
  protected readonly worksMax = computed(() => this.distribution()?.academicWorksGrade ?? 0);
  protected readonly maxTotal = computed(() => this.distribution()?.finalGrade ?? 0);

  protected readonly gradebook = computed<Gradebook>(() => {
    const rows = new Map<number, GradebookRow>();
    const newRow = (studentId: number, studentName: string, ra: string): GradebookRow => ({
      studentId,
      studentName,
      ra,
      cells: new Map(),
      worksTotal: 0,
      total: 0,
    });
    for (const student of this.students()) {
      rows.set(student.id, newRow(student.id, student.name, student.ra));
    }

    const ordered = [...this.grades()].sort(
      (a, b) => (a.created ?? '').localeCompare(b.created ?? '') || a.id - b.id,
    );
    const period = this.selectedPeriod();
    const columns: GradebookColumn[] = period == null
      ? [RECOVERY_COLUMN]
      : [{ key: EXAM_KEY, label: EXAM_COLUMN, kind: 'exam' }];
    const columnKeys = new Set(columns.map((column) => column.key));
    const addColumn = (label: string, formula?: string | null, composition?: CompositionConfig | null) => {
      const key = this.columnKey(label);
      const existing = columns.find((column) => column.key === key);
      // A column takes the formula of its first grade that has one, and the settings of its
      // most recent composite grade (grades come oldest first).
      if (existing) {
        if (formula && !existing.formula) existing.formula = formula;
        if (composition) {
          if (existing.composition && !sameConfig(existing.composition, composition)) existing.configMismatch = true;
          existing.composition = compositionConfig(composition);
        }
        return;
      }
      columnKeys.add(key);
      columns.push({
        key,
        label: label.trim(),
        kind: 'work',
        ...(formula ? { formula } : {}),
        ...(composition ? { composition: compositionConfig(composition) } : {}),
      });
    };

    for (const grade of ordered) {
      let row = rows.get(grade.studentId);
      if (!row) {
        row = newRow(grade.studentId, grade.studentName, '');
        rows.set(grade.studentId, row);
      }
      const recovery = grade.type === 'RECOVERY';
      if (recovery ? period !== null : period === null || grade.period !== period) continue;

      const exam = isExam(grade);
      const key = recovery ? RECOVERY_KEY : exam ? EXAM_KEY : this.columnKey(grade.description);
      if (!exam && !recovery) addColumn(grade.description ?? '', grade.formula, grade.composition);
      const cell = row.cells.get(key) ?? [];
      cell.push(grade);
      row.cells.set(key, cell);
      if (!exam && !recovery) row.worksTotal += workPoints(grade);
      if (!recovery) row.total += exam ? this.examContribution(grade.grade) : workPoints(grade);
    }
    if (period != null) {
      for (const column of this.newColumns().get(period) ?? []) {
        addColumn(column.label, column.formula, column.composition);
      }
    }

    return {
      columns,
      rows: [...rows.values()].sort((a, b) => this.collator.compare(a.studentName, b.studentName)),
    };
  });

  /**
   * True once the gradebook loaded with nobody in it. The page then leads with
   * the CSV import instead of the (empty) table.
   */
  protected readonly noStudents = computed(
    () => !this.loadingGradebook() && !this.gradebookFailed() && this.gradebook().rows.length === 0,
  );

  /** Why the new column name can't be used, beyond the field validators. */
  protected readonly columnIssue = computed(() => {
    const key = this.columnKey(this.columnName());
    if (!key) return null;
    if (key === this.columnKey(EXAM_COLUMN)) return `"${EXAM_COLUMN}" é a coluna da prova. Escolha outro nome para o trabalho.`;
    if (this.gradebook().columns.some((column) => column.key === key)) return 'Já existe uma coluna com esse nome.';
    return null;
  });

  /** Why the new column's formula is invalid (checked with the highest grade and this period's limits). */
  protected readonly columnFormulaIssue = computed(() => {
    const formula = this.columnFormula().trim();
    if (!formula) return null;
    const error = formulaError(formula, this.formulaVariables(GRADE_SCALE));
    return error ? `Fórmula inválida. ${error}` : null;
  });

  /** Variables a formula sees in the selected period, with the value typed as grade. */
  private formulaVariables(grade: number): FormulaVariables {
    return {
      grade,
      academicWorksGrade: this.worksMax(),
      examGrade: this.examMax(),
      finalGrade: this.maxTotal(),
    };
  }

  /** The row and column of the cell being edited. */
  private readonly editingCell = computed(() => {
    const ref = this.editing();
    if (!ref) return null;
    const book = this.gradebook();
    const row = book.rows.find((candidate) => candidate.studentId === ref.studentId);
    const column = book.columns.find((candidate) => candidate.key === ref.columnKey);
    return row && column ? { row, column } : null;
  });

  /** Why the typed value can't be saved, or null. An empty value clears the cell. */
  protected readonly draftIssue = computed(() => {
    const cell = this.editingCell();
    const text = this.normalizedDraft();
    if (!cell || cell.column.composition || text === '') return null;

    const typed = Number(text);
    if (!Number.isFinite(typed) || typed < 0) return 'Informe um número maior ou igual a zero.';

    const { row, column } = cell;
    const formula = this.cellFormula(row, column);
    const maximum = this.cellMax(row, column);
    if (typed > maximum + EPSILON) {
      switch (column.kind) {
        case 'exam': return `A nota da prova vai de 0 a ${this.format(GRADE_SCALE)}.`;
        case 'recovery': return `A nota da recuperação vai de 0 a ${this.format(maximum)}.`;
        case 'work': return formula
          ? `A nota vai de 0 a ${this.format(GRADE_SCALE)}.`
          : `A soma dos trabalhos não pode passar de ${this.format(this.worksMax())}. Disponível: ${this.format(maximum)}.`;
      }
    }
    if (Math.abs(typed - round2(typed)) > EPSILON) return 'Informe uma nota com até duas casas decimais.';
    if (formula) {
      // Checked locally for early feedback; the API has the final word.
      const points = this.previewPoints(formula, typed);
      const available = this.availablePoints(row, column);
      if (points != null && points < -EPSILON) return 'Pela fórmula, essa nota vale menos que 0.';
      if (points != null && points > available + EPSILON) {
        return `Pela fórmula, essa nota vale ${this.format(points)} e a soma dos trabalhos não pode passar de ${this.format(this.worksMax())}. Disponível: ${this.format(available)}.`;
      }
    }
    return null;
  });

  /**
   * While an exam cell, or a work cell with a formula, is edited with a valid value: what it
   * adds to the period grade (score × examGrade / 10, or the formula's result), rounded up
   * like the API does. Wrapped so that 0 still renders.
   */
  protected readonly draftValue = computed(() => {
    const cell = this.editingCell();
    const text = this.normalizedDraft();
    if (!cell || cell.column.composition || text === '' || this.draftIssue()) return null;
    if (cell.column.kind === 'exam') return { weighted: this.roundUp(this.examContribution(Number(text))) };
    const formula = this.cellFormula(cell.row, cell.column);
    const points = formula ? this.previewPoints(formula, Number(text)) : null;
    return points == null ? null : { weighted: this.roundUp(points) };
  });

  /** Whether the selected period has a written + presentation column (the header then takes two rows). */
  protected readonly hasComposite = computed(() => this.gradebook().columns.some((column) => column.composition));

  /** Number of table columns: a written + presentation work takes 3. */
  protected readonly columnCount = computed(() =>
    this.gradebook().columns.reduce((count, column) => count + (column.composition ? 3 : 1), 3),
  );

  /**
   * While a written + presentation cell is edited: the composition it would send (null when both
   * parts are empty) and the cell. Scores are NaN when not a number.
   */
  private readonly compositeEdit = computed(() => {
    const cell = this.editingCell();
    const draft = this.compositeDraft();
    const config = cell && this.cellConfig(cell.row, cell.column);
    if (!cell || !draft || !config) return null;
    const written = parseDecimal(draft.written);
    const presentation = parseDecimal(draft.presentation);
    return {
      ...cell,
      input: written == null && presentation == null ? null : compositionInput(config, written, presentation),
    };
  });

  /** Why the two parts typed can't be saved, or null. Both empty: not done (deletes the grade). */
  protected readonly compositeIssue = computed(() => {
    const edit = this.compositeEdit();
    if (!edit?.input) return null;
    const error = workGradeError(edit.input);
    if (error) return error;

    // Checked locally for early feedback; the API has the final word.
    const { row, column, input } = edit;
    const score = calculateWorkGrade(input).finalScore;
    const formula = this.cellFormula(row, column);
    const points = formula ? this.previewPoints(formula, score) : score;
    const available = this.availablePoints(row, column);
    if (points != null && points < -EPSILON) return 'Pela fórmula, essa nota vale menos que 0.';
    if (points != null && points > available + EPSILON) {
      const limit = `a soma dos trabalhos não pode passar de ${this.format(this.worksMax())}. Disponível: ${this.format(available)}.`;
      return formula
        ? `Pela fórmula, a nota ${this.format(score)} vale ${this.format(points)} e ${limit}`
        : `A nota calculada (${this.format(score)}) passa do limite: ${limit}`;
    }
    return null;
  });

  /** Preview of the grade being typed: the calculated score, how, and the formula's result. */
  protected readonly compositePreview = computed(() => {
    const edit = this.compositeEdit();
    if (!edit?.input || this.compositeIssue()) return null;
    const result = calculateWorkGrade(edit.input);
    const formula = this.cellFormula(edit.row, edit.column);
    const points = formula ? this.previewPoints(formula, result.finalScore) : null;
    return {
      score: result.finalScore,
      outcome: result.outcome,
      label: outcomeLabel(result.outcome),
      zeroed: isZeroedOutcome(result.outcome),
      weighted: points == null ? null : this.roundUp(points),
    };
  });

  /** What the settings modal edits: the column, its grades in the period and the period's limits. */
  protected readonly configTarget = computed<WorkConfigTarget | null>(() => {
    const key = this.configKey();
    const book = this.gradebook();
    const column = book.columns.find((candidate) => candidate.key === key);
    if (!column?.composition) return null;
    return {
      label: column.label,
      config: column.composition,
      formula: column.formula ?? null,
      mismatch: !!column.configMismatch,
      entries: book.rows.flatMap((row) => {
        const grades = row.cells.get(column.key) ?? [];
        const otherWorks = row.worksTotal - sum(grades);
        return grades.map((grade) => ({ grade, studentName: row.studentName, otherWorks }));
      }),
      variables: { academicWorksGrade: this.worksMax(), examGrade: this.examMax(), finalGrade: this.maxTotal() },
    };
  });

  constructor() {
    effect((onCleanup) => {
      const routeId = this.id();
      const requests = new Subscription();
      this.requests = requests;
      this.discipline.set(null);
      this.grades.set([]);
      this.students.set([]);
      this.newColumns.set(new Map());
      this.selectedPeriod.set(null);
      this.finalGrades.set(new Map());
      this.loadingFinalGrades.set(false);
      this.finalGradesFailed.set(false);
      this.gradebookRefreshPending = false;
      this.finalGradesRefreshPending = false;
      this.savingCells.set(new Set());
      this.saving.set(false);
      this.cancelEdit();
      this.cellError.set(null);
      this.configKey.set(null);
      this.closeAction();
      this.loadDiscipline(routeId);
      onCleanup(() => requests.unsubscribe());
    });

    // Focus the cell editor whenever it opens on a new cell.
    effect(() => {
      const element = this.cellInput()?.nativeElement;
      if (element && this.editing()) {
        element.focus();
        element.select();
      }
    });

    // Same for a written + presentation cell, on the part that was clicked.
    effect(() => {
      const part = this.editingPart();
      const element = (part === 'presentation' ? this.presentationInput() : this.writtenInput())?.nativeElement;
      if (element && this.editing() && document.activeElement !== element) {
        element.focus();
        element.select();
      }
    });

    // A written + presentation work starts from the default settings and a formula that scales its
    // grade (0 to 10) to the works limit; the formula can still be edited or removed.
    this.columnForm.controls.work.disable();
    this.columnForm.controls.entry.valueChanges.pipe(takeUntilDestroyed()).subscribe((entry) => {
      const { work, formula } = this.columnForm.controls;
      if (entry === 'composite') {
        work.enable();
        if (!formula.value.trim()) formula.setValue(DEFAULT_WORK_FORMULA);
      } else {
        work.disable();
        if (formula.value.trim() === DEFAULT_WORK_FORMULA) formula.setValue('');
      }
    });
  }

  protected loadDiscipline(routeId = this.id()): void {
    const id = Number(routeId);
    if (!/^\d+$/.test(routeId) || !Number.isSafeInteger(id) || id < 1) {
      this.loadError.set('Disciplina inválida.');
      this.loading.set(false);
      return;
    }

    this.loading.set(true);
    this.loadError.set(null);
    this.requests.add(this.disciplineService.findById(id).subscribe({
      next: (discipline) => {
        this.discipline.set(discipline);
        this.selectedPeriod.set(this.periods()[0]?.period ?? null);
        this.loading.set(false);
        this.loadGradebook(discipline.id);
      },
      error: () => {
        this.loadError.set('Não foi possível carregar a disciplina. Verifique se ela existe.');
        this.loading.set(false);
      },
    }));
  }

  /** Loads the students and this discipline's grades together. */
  protected loadGradebook(disciplineId: number): void {
    if (this.savingCells().size > 0) {
      this.gradebookRefreshPending = true;
      return;
    }
    this.gradebookRefreshPending = false;
    this.gradebookRequest?.unsubscribe();
    this.loadFinalGrades(disciplineId);
    this.cancelEdit();
    this.loadingGradebook.set(true);
    this.gradebookFailed.set(false);
    this.gradebookRequest = forkJoin({
      students: this.disciplineService.findStudents(disciplineId),
      grades: this.gradeService.findAll({ disciplineId }),
    }).subscribe({
      next: ({ students, grades }) => {
        this.students.set([...students].sort((a, b) => this.collator.compare(a.name, b.name)));
        this.grades.set(grades);
        this.loadingGradebook.set(false);
        // No students yet: open the CSV import as the first action.
        if (this.noStudents() && this.action() === null) {
          this.studentMode.set('csv');
          this.action.set('students');
        }
      },
      error: () => {
        this.gradebookFailed.set(true);
        this.loadingGradebook.set(false);
      },
    });
    this.requests.add(this.gradebookRequest);
  }

  protected loadFinalGrades(disciplineId: number): void {
    this.finalGradesRefreshPending = false;
    this.finalGradesRequest?.unsubscribe();
    this.loadingFinalGrades.set(true);
    this.finalGradesFailed.set(false);
    this.finalGradesRequest = this.disciplineService.findFinalGrades(disciplineId).subscribe({
      next: (grades) => {
        this.finalGrades.set(new Map(grades.map((grade) => [grade.studentId, grade])));
        this.loadingFinalGrades.set(false);
      },
      error: () => {
        this.finalGradesFailed.set(true);
        this.loadingFinalGrades.set(false);
      },
    });
    this.requests.add(this.finalGradesRequest);
  }

  protected selectPeriod(period: number | null): void {
    if (period === this.selectedPeriod()) return;
    this.cancelEdit();
    this.cellError.set(null);
    this.configKey.set(null);
    if (this.action() === 'column') this.closeAction();
    this.selectedPeriod.set(period);
  }

  // ---------------------------------------------------------------- cells

  protected cellGrades(row: GradebookRow, column: GradebookColumn): Grade[] {
    return row.cells.get(column.key) ?? [];
  }

  protected isEditing(row: GradebookRow, column: GradebookColumn): boolean {
    const ref = this.editing();
    return ref?.studentId === row.studentId && ref.columnKey === column.key;
  }

  protected isSaving(row: GradebookRow, column: GradebookColumn): boolean {
    return this.savingCells().has(cellId({ studentId: row.studentId, columnKey: column.key }));
  }

  /**
   * A cell can be edited unless it holds several grades (older data) or a save
   * for the same student is in flight, since its limits depend on that result.
   */
  protected canEdit(row: GradebookRow, column: GradebookColumn): boolean {
    const grades = this.cellGrades(row, column);
    if (grades.length > 1) return false;
    if (column.kind === 'recovery' && grades.length === 0 && (
      this.loadingFinalGrades() || this.finalGradesFailed() || !this.finalGrades().get(row.studentId)?.recoveryRequired
    )) return false;
    const prefix = `${row.studentId}|`;
    return ![...this.savingCells()].some((id) => id.startsWith(prefix));
  }

  /**
   * Formula applied to a work cell's value: its grade's formula, or the column's for a cell
   * without a grade yet. Null for exam and recovery cells.
   */
  protected cellFormula(row: GradebookRow, column: GradebookColumn): string | null {
    if (column.kind !== 'work') return null;
    const current = this.cellGrades(row, column)[0];
    return (current ? current.formula : column.formula) || null;
  }

  /**
   * Settings of a written + presentation cell: its grade's, or the column's for a cell without a
   * composite grade yet. Null when the column is not a written + presentation work.
   */
  protected cellConfig(row: GradebookRow, column: GradebookColumn): CompositionConfig | null {
    if (!column.composition) return null;
    const composition = this.cellGrades(row, column)[0]?.composition;
    return composition ? compositionConfig(composition) : column.composition;
  }

  /** Composition of the cell's grade, if it has one. */
  protected cellComposition(row: GradebookRow, column: GradebookColumn): GradeComposition | null {
    return this.cellGrades(row, column)[0]?.composition ?? null;
  }

  /** Summary of a written + presentation column's settings, for its header. */
  protected columnSummary(column: GradebookColumn): string {
    return column.composition ? configSummary(column.composition, this.locale, column.formula) : '';
  }

  /** Small badge for a grade not calculated as a plain weighted average, or null. */
  protected outcomeBadge(composition: GradeComposition | null): { text: string; zeroed: boolean; title: string } | null {
    if (!composition || composition.outcome === 'WEIGHTED') return null;
    const zeroed = isZeroedOutcome(composition.outcome);
    const percent = new Intl.NumberFormat(this.locale, { maximumFractionDigits: 2 });
    const [written, presentation] = weightPercentages(
      composition.effectiveWrittenWeight, composition.effectivePresentationWeight,
    ) ?? [0, 0];
    return {
      text: zeroed
        ? 'zerada'
        : composition.outcome === 'OPTIONAL_MISSING_REDISTRIBUTED' ? 'peso redistribuído' : 'conta 0 no peso',
      zeroed,
      title: `${outcomeLabel(composition.outcome)}. Pesos efetivos: escrita ${percent.format(written)}%`
        + ` · apresentação ${percent.format(presentation)}%`,
    };
  }

  /** Highest value the cell accepts, in the same scale it is typed in, for the input's hint. */
  protected cellMax(row: GradebookRow, column: GradebookColumn): number {
    if (column.kind === 'exam') return GRADE_SCALE;
    if (column.kind === 'recovery') return this.discipline()?.recoveryGrade ?? 0;
    // With a formula the value typed is the formula's input (0 to 10), not points.
    if (this.cellFormula(row, column)) return GRADE_SCALE;
    return this.availablePoints(row, column);
  }

  /** Works points still available in the period for this cell (formulas applied). */
  private availablePoints(row: GradebookRow, column: GradebookColumn): number {
    const otherWorks = row.worksTotal - sum(row.cells.get(column.key));
    return Math.max(0, this.worksMax() - otherWorks);
  }

  protected periodTotal(row: GradebookRow): number {
    if (!this.loadingFinalGrades() && !this.finalGradesFailed() && !this.finalGradesRefreshPending) {
      const result = this.finalGrades().get(row.studentId)?.periods.find(
        (period) => period.period === this.selectedPeriod(),
      );
      if (result) return result.finalGrade;
    }
    return this.roundUp(Math.min(row.total, this.maxTotal()));
  }

  /**
   * Opens a cell's editor. A written + presentation cell opens both parts, focused on the part
   * clicked (the written part when the grade was).
   */
  protected startEdit(row: GradebookRow, column: GradebookColumn, part: CompositePart = 'written'): void {
    if (!this.canEdit(row, column) || this.loadingGradebook()) return;
    this.cellError.set(null);
    const current = this.cellGrades(row, column)[0];
    if (column.composition) {
      const composition = current?.composition;
      const text = (score: number | null | undefined) => (score == null ? '' : String(score));
      this.draft.set('');
      this.compositeDraft.set({
        // A grade typed directly becomes the written part.
        written: composition ? text(composition.writtenScore) : text(current?.grade),
        presentation: text(composition?.presentationScore),
      });
      this.editingPart.set(part === 'presentation' ? 'presentation' : 'written');
    } else {
      this.compositeDraft.set(null);
      this.draft.set(current ? String(current.grade) : '');
    }
    this.editing.set({ studentId: row.studentId, columnKey: column.key });
  }

  protected cancelEdit(): void {
    this.editing.set(null);
    this.draft.set('');
    this.compositeDraft.set(null);
  }

  protected setCompositeDraft(part: Exclude<CompositePart, 'grade'>, value: string): void {
    this.compositeDraft.update((draft) => draft && { ...draft, [part]: value });
  }

  /** Saves a written + presentation cell when the focus leaves the pair (not when it moves between both parts). */
  protected onCompositeBlur(event: FocusEvent, row: GradebookRow, column: GradebookColumn): void {
    const next = event.relatedTarget;
    if (next && (next === this.writtenInput()?.nativeElement || next === this.presentationInput()?.nativeElement)) return;
    if (this.isEditing(row, column)) this.commit('stay');
  }

  protected onCellKeydown(event: KeyboardEvent): void {
    if (event.key === 'Enter') {
      event.preventDefault();
      this.commit('down');
    } else if (event.key === 'Escape') {
      event.preventDefault();
      this.cancelEdit();
    }
  }

  /** Saves on blur, unless the editor already moved on (Enter) or was cancelled. */
  protected onCellBlur(row: GradebookRow, column: GradebookColumn): void {
    if (this.isEditing(row, column)) this.commit('stay');
  }

  /**
   * Saves the edited cell: creates, updates or (when cleared) deletes its grade.
   * With 'down', the editor moves to the same column in the next student.
   */
  protected commit(next: 'down' | 'stay'): void {
    const cell = this.editingCell();
    if (cell?.column.composition) {
      this.commitComposite(next);
      return;
    }
    const disciplineId = this.discipline()?.id;
    if (!cell || disciplineId == null || this.draftIssue()) return;

    const { row, column } = cell;
    const period = this.selectedPeriod();
    const text = this.normalizedDraft();
    const existing = this.cellGrades(row, column)[0];

    let request$: Observable<Grade | null> | null = null;
    if (text === '') {
      if (existing) request$ = this.gradeService.delete(existing.id).pipe(map(() => null));
    } else {
      const value = round2(Number(text));
      if (!existing) {
        const fields = { disciplineId, studentId: row.studentId, grade: value, description: column.label };
        request$ = this.gradeService.create(period == null
          ? { ...fields, type: 'RECOVERY' }
          : column.kind === 'exam'
            ? { ...fields, period, type: 'EXAM' }
            : { ...fields, period, type: 'ASSIGNMENT', ...(column.formula ? { formula: column.formula } : {}) });
      } else if (Math.abs(existing.grade - value) > EPSILON) {
        request$ = this.gradeService.update(existing.id, { grade: value });
      }
    }

    this.moveEditor(next === 'down' ? this.rowBelow(row) : null, column);
    if (request$) this.saveCell(row, column, existing, request$, period, disciplineId);
  }

  /**
   * Saves a written + presentation cell. A new grade is POSTed with the column's settings and formula
   * plus both scores (never a grade); an existing one is PATCHed with its whole composition, since the
   * API replaces it. Both parts empty deletes the grade: that is never sent as a zeroed work.
   */
  private commitComposite(next: 'down' | 'stay'): void {
    const edit = this.compositeEdit();
    const disciplineId = this.discipline()?.id;
    const period = this.selectedPeriod();
    if (!edit || disciplineId == null || period == null || this.compositeIssue()) return;

    const { row, column, input } = edit;
    const existing = this.cellGrades(row, column)[0];
    let request$: Observable<Grade | null> | null = null;
    if (!input) {
      if (existing) request$ = this.gradeService.delete(existing.id).pipe(map(() => null));
    } else {
      const round = (score: number | null) => (score == null ? null : round2(score));
      const composition = { ...input, writtenScore: round(input.writtenScore), presentationScore: round(input.presentationScore) };
      if (!existing) {
        request$ = this.gradeService.create({
          disciplineId,
          studentId: row.studentId,
          period,
          type: 'ASSIGNMENT',
          description: column.label,
          ...(column.formula ? { formula: column.formula } : {}),
          composition,
        });
      } else if (
        !existing.composition ||
        existing.composition.writtenScore !== composition.writtenScore ||
        existing.composition.presentationScore !== composition.presentationScore
      ) {
        request$ = this.gradeService.update(existing.id, { composition });
      }
    }

    this.moveEditor(next === 'down' ? this.rowBelow(row) : null, column, this.editingPart());
    if (request$) this.saveCell(row, column, existing, request$, period, disciplineId);
  }

  /** Sends a cell's request, then puts the grade saved in place (or reports why it failed). */
  private saveCell(
    row: GradebookRow,
    column: GradebookColumn,
    existing: Grade | undefined,
    request$: Observable<Grade | null>,
    period: number | null,
    disciplineId: number,
  ): void {
    const id = cellId({ studentId: row.studentId, columnKey: column.key });
    this.savingCells.update((cells) => new Set(cells).add(id));
    this.requests.add(request$.subscribe({
      next: (saved) => {
        this.grades.update((grades) => {
          const others = grades.filter((grade) => grade.id !== existing?.id);
          return saved ? [...others, saved] : others;
        });
        // The new column is now backed by a grade.
        if (saved && column.kind === 'work' && period != null) {
          this.newColumns.update((columns) => new Map(columns).set(
            period, (columns.get(period) ?? []).filter((created) => this.columnKey(created.label) !== column.key),
          ));
        }
        this.finalGradesRefreshPending = true;
        this.clearSaving(id, disciplineId);
      },
      error: (error: unknown) => {
        const reason = apiErrorMessage(error);
        this.cellError.set(
          `Não foi possível salvar a nota de ${row.studentName} em "${column.label}".` +
            (reason ? ` ${reason}` : ' Tente novamente.'),
        );
        this.clearSaving(id, disciplineId);
      },
    }));
  }

  // ---------------------------------------------------------------- work settings

  protected openConfig(column: GradebookColumn): void {
    if (!column.composition) return;
    this.cancelEdit();
    this.configKey.set(column.key);
  }

  protected closeConfig(): void {
    this.configKey.set(null);
  }

  /** The settings modal updated the column's grades: reload them and the final grades. */
  protected onConfigApplied(disciplineId: number): void {
    this.loadGradebook(disciplineId);
  }

  /** New settings for a column that has no grade yet: they only live on this page until its first grade. */
  protected onConfigChanged({ config, formula }: WorkConfigChange): void {
    const key = this.configKey();
    const period = this.selectedPeriod();
    this.configKey.set(null);
    if (period == null) return;
    this.newColumns.update((columns) => new Map(columns).set(period, (columns.get(period) ?? []).map(
      (column) => (this.columnKey(column.label) === key ? { ...column, formula, composition: config } : column),
    )));
  }

  // ---------------------------------------------------------------- actions

  protected openColumn(): void {
    this.closeAction();
    this.action.set('column');
  }

  protected openStudents(): void {
    this.closeAction();
    this.action.set('students');
  }

  protected setStudentMode(mode: 'csv' | 'manual'): void {
    if (this.saving() || this.studentMode() === mode) return;
    this.studentMode.set(mode);
    this.actionError.set(null);
  }

  protected closeAction(): void {
    this.action.set(null);
    this.actionError.set(null);
    this.columnForm.reset();
    this.studentForm.reset();
    this.selectedCsv.set(null);
    this.importedStudents.set(null);
    this.addedStudents.set([]);
  }

  /** Adds an academic work column and starts filling it from the first student. */
  protected addColumn(): void {
    const period = this.selectedPeriod();
    if (period == null || this.columnForm.invalid || this.columnIssue() || this.columnFormulaIssue()) return;
    const raw = this.columnForm.getRawValue();
    const name = raw.name.trim();
    const formula = raw.formula.trim() || null;
    const composition = raw.entry === 'composite' ? readWorkConfig(raw.work) : null;
    this.newColumns.update((columns) => new Map(columns).set(
      period, [...(columns.get(period) ?? []), { label: name, formula, composition }],
    ));
    this.closeAction();

    const first = this.gradebook().rows[0];
    if (first) {
      this.startEdit(first, {
        key: this.columnKey(name),
        label: name,
        kind: 'work',
        ...(formula ? { formula } : {}),
        ...(composition ? { composition } : {}),
      });
    }
  }

  protected selectCsv(files: File[]): void {
    this.selectedCsv.set(files[0] ?? null);
    this.actionError.set(null);
    this.importedStudents.set(null);
  }

  protected importStudents(disciplineId: number): void {
    const file = this.selectedCsv();
    if (!file || this.saving()) return;

    this.saving.set(true);
    this.actionError.set(null);
    this.requests.add(this.studentService.importCsv(disciplineId, file).subscribe({
      next: (students) => {
        this.saving.set(false);
        this.selectedCsv.set(null);
        this.dropZone()?.clear();
        this.importedStudents.set(students);
        this.loadGradebook(disciplineId);
      },
      error: () => {
        this.saving.set(false);
        this.actionError.set('Não foi possível importar o arquivo CSV. Tente novamente.');
      },
    }));
  }

  protected importAnother(): void {
    this.importedStudents.set(null);
    this.actionError.set(null);
  }

  protected addStudent(disciplineId: number): void {
    if (this.studentForm.invalid || this.saving()) return;
    const { name, ra } = this.studentForm.getRawValue();
    const registration = ra.trim();
    const pending = this.pendingEnrollments.get(registration);

    this.saving.set(true);
    this.actionError.set(null);
    const enrollment$ = pending
      ? this.disciplineService.enrollStudent(disciplineId, pending.id)
      : this.studentService.create({ name: name.trim(), ra: registration }).pipe(
          tap((student) => this.pendingEnrollments.set(registration, student)),
          switchMap((student) => this.disciplineService.enrollStudent(disciplineId, student.id)),
        );
    this.requests.add(enrollment$.subscribe({
      next: (student) => {
        this.pendingEnrollments.delete(registration);
        this.saving.set(false);
        this.addedStudents.update((list) => [student, ...list]);
        this.studentForm.reset();
        this.loadGradebook(disciplineId);
      },
      error: () => {
        this.saving.set(false);
        this.actionError.set(this.pendingEnrollments.has(registration)
          ? 'O estudante foi cadastrado, mas a matrícula falhou. Tente novamente para concluir a matrícula.'
          : 'Não foi possível cadastrar o estudante. Verifique se o RA já existe.');
      },
    }));
  }

  // ---------------------------------------------------------------- helpers

  /** Local preview of a formula's result; null when it can't be evaluated (the API reports why). */
  private previewPoints(formula: string, grade: number): number | null {
    try {
      return evaluateFormula(formula, this.formulaVariables(grade));
    } catch {
      return null;
    }
  }

  private examContribution(score: number): number {
    return score * this.examMax() / GRADE_SCALE;
  }

  private roundUp(value: number): number {
    return Math.ceil(value * 10 - EPSILON) / 10;
  }

  private rowBelow(row: GradebookRow): GradebookRow | null {
    const rows = this.gradebook().rows;
    return rows[rows.findIndex((candidate) => candidate.studentId === row.studentId) + 1] ?? null;
  }

  private moveEditor(row: GradebookRow | null, column: GradebookColumn, part?: CompositePart): void {
    if (row && this.canEdit(row, column)) {
      this.startEdit(row, column, part);
    } else {
      this.cancelEdit();
    }
  }

  private clearSaving(id: string, disciplineId: number): void {
    this.savingCells.update((cells) => {
      const next = new Set(cells);
      next.delete(id);
      return next;
    });
    if (this.savingCells().size !== 0) return;
    if (this.gradebookRefreshPending) this.loadGradebook(disciplineId);
    else if (this.finalGradesRefreshPending) this.loadFinalGrades(disciplineId);
  }

  /** Accepts a decimal comma, as typed in pt-BR. */
  private normalizedDraft(): string {
    return this.draft().trim().replace(',', '.');
  }

  private format(value: number): string {
    return this.numberFormat.format(Math.max(0, value));
  }

  private columnKey(description: string | null | undefined): string {
    return (description ?? '').trim().toLocaleLowerCase();
  }
}
