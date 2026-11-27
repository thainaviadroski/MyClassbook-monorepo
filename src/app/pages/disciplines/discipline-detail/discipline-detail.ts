import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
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
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, Subscription, forkJoin, map, switchMap } from 'rxjs';

import { DragZoneFile } from '../../../components/drag-zone-file/drag-zone-file';
import { Skeleton } from '../../../components/skeleton/skeleton';
import { DisciplineService, GradeService, StudentService } from '../../../services';
import { Discipline, Grade, GradeType, Student } from '../../../shared/models';
import { notBlank } from '../../../shared/validators/not-blank.validator';

/** Highest value a grade cap may reach when the discipline doesn't define it. */
const GRADE_SCALE = 10;
/** Tolerance for floating-point sums such as 0.1 + 0.2. */
const EPSILON = 1e-9;
/** Label of the exam column, also sent as the exam grade's description. */
export const EXAM_COLUMN = 'Prova';
/** Key of the exam column. It can't clash with a work column, whose keys come from descriptions. */
const EXAM_KEY = '\u0000exam';
/** Type sent for grades of the academic work columns. */
const WORK_TYPE: GradeType = 'ASSIGNMENT';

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
  kind: 'exam' | 'work';
}

export interface GradebookRow {
  studentId: number;
  studentName: string;
  /** Empty when the student only appears through a grade. */
  ra: string;
  /** Grades per column key. Normally one; older data may hold more. */
  cells: Map<string, Grade[]>;
  examTotal: number;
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

function sum(grades: readonly Grade[] | undefined): number {
  return (grades ?? []).reduce((total, grade) => total + grade.grade, 0);
}

/**
 * The API's explanation of a failed request: its field errors ("campo: motivo")
 * or its message, unless that is the generic "Validation failed".
 */
function apiErrorMessage(error: unknown): string | null {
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

/** Rounds to the 2 decimals the API keeps. */
function round2(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

/** A positive cap from the discipline, or the grade scale when it isn't set. */
function cap(value: number | null | undefined): number {
  return value != null && value > 0 ? value : GRADE_SCALE;
}

@Component({
  selector: 'app-discipline-detail',
  imports: [DatePipe, DecimalPipe, DragZoneFile, ReactiveFormsModule, RouterLink, Skeleton],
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

  private readonly dropZone = viewChild(DragZoneFile);
  private readonly cellInput = viewChild<ElementRef<HTMLInputElement>>('cellInput');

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

  /** Work columns created here that have no grade yet (they only live on this page). */
  protected readonly newColumns = signal<string[]>([]);

  /** The cell being edited, its text, and the cells whose save is in flight. */
  protected readonly editing = signal<CellRef | null>(null);
  protected readonly draft = signal('');
  protected readonly savingCells = signal<ReadonlySet<string>>(new Set());
  protected readonly cellError = signal<string | null>(null);

  protected readonly action = signal<'column' | 'students' | null>(null);
  protected readonly studentMode = signal<'csv' | 'manual'>('csv');
  protected readonly saving = signal(false);
  protected readonly actionFailed = signal(false);
  protected readonly selectedCsv = signal<File | null>(null);
  protected readonly importedStudents = signal<Student[] | null>(null);
  protected readonly addedStudents = signal<Student[]>([]);
  protected readonly csvTypes = ['.csv'];

  protected readonly columnForm = this.fb.group({
    name: ['', [notBlank, Validators.maxLength(100)]],
  });

  protected readonly studentForm = this.fb.group({
    name: ['', [notBlank, Validators.maxLength(255)]],
    ra: ['', [notBlank, Validators.maxLength(20)]],
  });

  private readonly columnName = toSignal(this.columnForm.controls.name.valueChanges, {
    initialValue: '',
  });

  /** Points the exam is worth. */
  protected readonly examMax = computed(() => cap(this.discipline()?.examGrade));
  /**
   * The exam is typed as the score the student got (0 to 10) and counts towards
   * the final grade as score × examGrade / 10. The API stores that weighted value
   * (it checks the EXAM grades against examGrade), so the score is converted on
   * save and converted back for display.
   */
  protected readonly examWeight = computed(() => this.examMax() / GRADE_SCALE);
  /** Points all academic works together are worth. */
  protected readonly worksMax = computed(() => cap(this.discipline()?.academicWorksGrade));
  /** Points a student can accumulate in this discipline. */
  protected readonly maxTotal = computed(() => cap(this.discipline()?.finalGrade));

  protected readonly gradebook = computed<Gradebook>(() => {
    const rows = new Map<number, GradebookRow>();
    const newRow = (studentId: number, studentName: string, ra: string): GradebookRow => ({
      studentId,
      studentName,
      ra,
      cells: new Map(),
      examTotal: 0,
      worksTotal: 0,
      total: 0,
    });
    for (const student of this.students()) {
      rows.set(student.id, newRow(student.id, student.name, student.ra));
    }

    const ordered = [...this.grades()].sort(
      (a, b) => (a.created ?? '').localeCompare(b.created ?? '') || a.id - b.id,
    );
    const columns: GradebookColumn[] = [{ key: EXAM_KEY, label: EXAM_COLUMN, kind: 'exam' }];
    const columnKeys = new Set([EXAM_KEY]);
    const addColumn = (label: string) => {
      const key = this.columnKey(label);
      if (columnKeys.has(key)) return;
      columnKeys.add(key);
      columns.push({ key, label: label.trim(), kind: 'work' });
    };

    for (const grade of ordered) {
      const exam = isExam(grade);
      const key = exam ? EXAM_KEY : this.columnKey(grade.description);
      if (!exam) addColumn(grade.description ?? '');
      let row = rows.get(grade.studentId);
      if (!row) {
        row = newRow(grade.studentId, grade.studentName, '');
        rows.set(grade.studentId, row);
      }
      const cell = row.cells.get(key) ?? [];
      cell.push(grade);
      row.cells.set(key, cell);
      if (exam) row.examTotal += grade.grade;
      else row.worksTotal += grade.grade;
      row.total += grade.grade;
    }
    for (const label of this.newColumns()) addColumn(label);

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
    if (!cell || text === '') return null;

    const typed = Number(text);
    if (!Number.isFinite(typed) || typed < 0) return 'Informe um número maior ou igual a zero.';

    const exam = cell.column.kind === 'exam';
    if (exam && typed > GRADE_SCALE + EPSILON) {
      return `A nota da prova vai de 0 a ${this.format(GRADE_SCALE)}.`;
    }

    const value = this.toStored(cell.column, typed);
    const { byCategory, byTotal } = this.limits(cell.row, cell.column);
    if (value > byCategory + EPSILON) {
      return exam
        ? `Com o peso da prova, a nota máxima permitida é ${this.format(byCategory / this.examWeight())}.`
        : `A soma dos trabalhos não pode passar de ${this.format(this.worksMax())}. Disponível: ${this.format(byCategory)}.`;
    }
    if (value > byTotal + EPSILON) {
      return exam
        ? `A soma das notas ultrapassa a nota final da disciplina. Nota máxima da prova: ${this.format(byTotal / this.examWeight())}.`
        : `A soma das notas ultrapassa a nota final da disciplina. Disponível: ${this.format(byTotal)}.`;
    }
    return null;
  });

  /**
   * While an exam cell is edited with a valid score, the value it adds to the
   * final grade (score × examGrade / 10). Wrapped so that 0 still renders.
   */
  protected readonly draftExamValue = computed(() => {
    const cell = this.editingCell();
    const text = this.normalizedDraft();
    if (cell?.column.kind !== 'exam' || text === '' || this.draftIssue()) return null;
    return { stored: this.toStored(cell.column, Number(text)) };
  });

  constructor() {
    effect((onCleanup) => {
      const routeId = this.id();
      const requests = new Subscription();
      this.requests = requests;
      this.discipline.set(null);
      this.grades.set([]);
      this.students.set([]);
      this.newColumns.set([]);
      this.savingCells.set(new Set());
      this.saving.set(false);
      this.cancelEdit();
      this.cellError.set(null);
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
    this.gradebookRequest?.unsubscribe();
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
    if (this.cellGrades(row, column).length > 1) return false;
    const prefix = `${row.studentId}|`;
    return ![...this.savingCells()].some((id) => id.startsWith(prefix));
  }

  /** Highest value the cell accepts, in the same scale it is typed in, for the input's hint. */
  protected cellMax(row: GradebookRow, column: GradebookColumn): number {
    const { byCategory, byTotal } = this.limits(row, column);
    const stored = Math.max(0, Math.min(byCategory, byTotal));
    return column.kind === 'exam' ? Math.min(GRADE_SCALE, stored / this.examWeight()) : stored;
  }

  /** The value shown and typed in a cell: the exam score (0 to 10) or the work's points. */
  protected shownGrade(grade: Grade, column: GradebookColumn): number {
    return column.kind === 'exam' ? grade.grade / this.examWeight() : grade.grade;
  }

  protected startEdit(row: GradebookRow, column: GradebookColumn): void {
    if (!this.canEdit(row, column) || this.loadingGradebook()) return;
    this.cellError.set(null);
    const current = this.cellGrades(row, column)[0];
    this.draft.set(current ? String(round2(this.shownGrade(current, column))) : '');
    this.editing.set({ studentId: row.studentId, columnKey: column.key });
  }

  protected cancelEdit(): void {
    this.editing.set(null);
    this.draft.set('');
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
    const disciplineId = this.discipline()?.id;
    if (!cell || disciplineId == null || this.draftIssue()) return;

    const { row, column } = cell;
    const text = this.normalizedDraft();
    const existing = this.cellGrades(row, column)[0];

    let request$: Observable<Grade | null> | null = null;
    if (text === '') {
      if (existing) request$ = this.gradeService.delete(existing.id).pipe(map(() => null));
    } else {
      const value = this.toStored(column, Number(text));
      if (!existing) {
        request$ = this.gradeService.create({
          disciplineId,
          studentId: row.studentId,
          grade: value,
          type: column.kind === 'exam' ? 'EXAM' : WORK_TYPE,
          description: column.label,
        });
      } else if (Math.abs(existing.grade - value) > EPSILON) {
        request$ = this.gradeService.update(existing.id, { grade: value });
      }
    }

    this.moveEditor(next === 'down' ? this.rowBelow(row) : null, column);
    if (!request$) return;

    const id = cellId({ studentId: row.studentId, columnKey: column.key });
    this.savingCells.update((cells) => new Set(cells).add(id));
    this.requests.add(request$.subscribe({
      next: (saved) => {
        this.grades.update((grades) => {
          const others = grades.filter((grade) => grade.id !== existing?.id);
          return saved ? [...others, saved] : others;
        });
        // The new column is now backed by a grade.
        if (saved) this.newColumns.update((names) => names.filter((name) => this.columnKey(name) !== column.key));
        this.clearSaving(id);
      },
      error: (error: unknown) => {
        const reason = apiErrorMessage(error);
        this.cellError.set(
          `Não foi possível salvar a nota de ${row.studentName} em "${column.label}".` +
            (reason ? ` ${reason}` : ' Tente novamente.'),
        );
        this.clearSaving(id);
      },
    }));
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
    this.actionFailed.set(false);
  }

  protected closeAction(): void {
    this.action.set(null);
    this.actionFailed.set(false);
    this.columnForm.reset();
    this.studentForm.reset();
    this.selectedCsv.set(null);
    this.importedStudents.set(null);
    this.addedStudents.set([]);
  }

  /** Adds an academic work column and starts filling it from the first student. */
  protected addColumn(): void {
    if (this.columnForm.invalid || this.columnIssue()) return;
    const name = this.columnForm.getRawValue().name.trim();
    this.newColumns.update((names) => [...names, name]);
    this.closeAction();

    const first = this.gradebook().rows[0];
    if (first) this.startEdit(first, { key: this.columnKey(name), label: name, kind: 'work' });
  }

  protected selectCsv(files: File[]): void {
    this.selectedCsv.set(files[0] ?? null);
    this.actionFailed.set(false);
    this.importedStudents.set(null);
  }

  protected importStudents(disciplineId: number): void {
    const file = this.selectedCsv();
    if (!file || this.saving()) return;

    this.saving.set(true);
    this.actionFailed.set(false);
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
        this.actionFailed.set(true);
      },
    }));
  }

  protected importAnother(): void {
    this.importedStudents.set(null);
    this.actionFailed.set(false);
  }

  protected addStudent(disciplineId: number): void {
    if (this.studentForm.invalid || this.saving()) return;
    const { name, ra } = this.studentForm.getRawValue();

    this.saving.set(true);
    this.actionFailed.set(false);
    // POST /students doesn't enroll the student, so enroll right after creating it.
    const created$ = this.studentService
      .create({ name: name.trim(), ra: ra.trim() })
      .pipe(switchMap((student) => this.disciplineService.enrollStudent(disciplineId, student.id)));
    this.requests.add(created$.subscribe({
      next: (student) => {
        this.saving.set(false);
        this.addedStudents.update((list) => [student, ...list]);
        this.studentForm.reset();
        this.loadGradebook(disciplineId);
      },
      error: () => {
        this.saving.set(false);
        this.actionFailed.set(true);
      },
    }));
  }

  // ---------------------------------------------------------------- helpers

  /**
   * Room left for a cell, ignoring its own current value: by its category
   * (exam or works) and by the discipline's final grade.
   */
  private limits(row: GradebookRow, column: GradebookColumn): { byCategory: number; byTotal: number } {
    const current = sum(row.cells.get(column.key));
    const [used, max] = column.kind === 'exam'
      ? [row.examTotal, this.examMax()]
      : [row.worksTotal, this.worksMax()];
    return {
      byCategory: max - (used - current),
      byTotal: this.maxTotal() - (row.total - current),
    };
  }

  private rowBelow(row: GradebookRow): GradebookRow | null {
    const rows = this.gradebook().rows;
    return rows[rows.findIndex((candidate) => candidate.studentId === row.studentId) + 1] ?? null;
  }

  private moveEditor(row: GradebookRow | null, column: GradebookColumn): void {
    if (row && this.canEdit(row, column)) {
      this.startEdit(row, column);
    } else {
      this.cancelEdit();
    }
  }

  private clearSaving(id: string): void {
    this.savingCells.update((cells) => {
      const next = new Set(cells);
      next.delete(id);
      return next;
    });
  }

  /** The value sent to the API for a typed value: the exam score is weighted, works are kept. */
  private toStored(column: GradebookColumn, typed: number): number {
    return round2(column.kind === 'exam' ? typed * this.examWeight() : typed);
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
