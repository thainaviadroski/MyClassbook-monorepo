import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, LOCALE_ID, computed, effect, inject, input, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription, forkJoin } from 'rxjs';

import { DragZoneFile } from '../../../components/drag-zone-file/drag-zone-file';
import { Skeleton } from '../../../components/skeleton/skeleton';
import { DisciplineService, GradeService, StudentService } from '../../../services';
import { Discipline, Grade, Student } from '../../../shared/models';
import { notBlank } from '../../../shared/validators/not-blank.validator';

/** Highest value a single grade, and a total without a discipline final grade, may reach. */
const GRADE_SCALE = 10;
/** Tolerance for floating-point sums such as 0.1 + 0.2. */
const EPSILON = 1e-9;

export interface GradebookRow {
  studentId: number;
  studentName: string;
  /** Empty when the student only appears through a grade. */
  ra: string;
  /** Grades per assessment (column key). */
  cells: Map<string, Grade[]>;
  total: number;
}

export interface Gradebook {
  /** Assessment labels in the order they were first graded. '' groups grades without a description. */
  columns: string[];
  rows: GradebookRow[];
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
  private readonly collator = new Intl.Collator(inject(LOCALE_ID), { sensitivity: 'base' });
  private requests = new Subscription();
  private gradebookRequest?: Subscription;

  private readonly dropZone = viewChild(DragZoneFile);

  readonly id = input.required<string>();

  protected readonly discipline = signal<Discipline | null>(null);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);

  /**
   * The API can't list a discipline's students, so the gradebook shows every
   * student next to this discipline's grades.
   */
  protected readonly students = signal<Student[]>([]);
  protected readonly grades = signal<Grade[]>([]);
  protected readonly loadingGradebook = signal(false);
  protected readonly gradebookFailed = signal(false);

  protected readonly action = signal<'grade' | 'students' | null>(null);
  protected readonly studentMode = signal<'csv' | 'manual'>('csv');
  protected readonly saving = signal(false);
  protected readonly actionFailed = signal(false);
  protected readonly selectedCsv = signal<File | null>(null);
  protected readonly importedStudents = signal<Student[] | null>(null);
  protected readonly addedStudents = signal<Student[]>([]);
  protected readonly csvTypes = ['.csv'];

  protected readonly gradeForm = this.fb.group({
    studentId: this.fb.control<number | null>(null, Validators.required),
    grade: this.fb.control<number | null>(null, [
      Validators.required,
      Validators.min(0),
      Validators.max(GRADE_SCALE),
    ]),
    description: ['', [notBlank, Validators.maxLength(100)]],
  });

  protected readonly studentForm = this.fb.group({
    name: ['', [notBlank, Validators.maxLength(255)]],
    ra: ['', [notBlank, Validators.maxLength(20)]],
  });

  private readonly gradeValue = toSignal(this.gradeForm.valueChanges, {
    initialValue: this.gradeForm.getRawValue(),
  });

  /**
   * Points a student can accumulate in this discipline. Grades are added over time
   * (exams, assignments…) and their sum may not exceed the discipline's final grade.
   */
  protected readonly maxTotal = computed(() => {
    const finalGrade = this.discipline()?.finalGrade;
    return finalGrade != null && finalGrade > 0 ? finalGrade : GRADE_SCALE;
  });

  protected readonly gradebook = computed<Gradebook>(() => {
    const rows = new Map<number, GradebookRow>();
    for (const student of this.students()) {
      rows.set(student.id, {
        studentId: student.id,
        studentName: student.name,
        ra: student.ra,
        cells: new Map(),
        total: 0,
      });
    }

    const ordered = [...this.grades()].sort(
      (a, b) => (a.created ?? '').localeCompare(b.created ?? '') || a.id - b.id,
    );
    const columns: string[] = [];
    const columnKeys = new Set<string>();

    for (const grade of ordered) {
      const key = this.assessmentKey(grade.description);
      if (!columnKeys.has(key)) {
        columnKeys.add(key);
        columns.push(grade.description?.trim() || '');
      }
      let row = rows.get(grade.studentId);
      if (!row) {
        row = { studentId: grade.studentId, studentName: grade.studentName, ra: '', cells: new Map(), total: 0 };
        rows.set(grade.studentId, row);
      }
      const cell = row.cells.get(key) ?? [];
      cell.push(grade);
      row.cells.set(key, cell);
      row.total += grade.grade;
    }

    return {
      columns,
      rows: [...rows.values()].sort((a, b) => this.collator.compare(a.studentName, b.studentName)),
    };
  });

  /** Assessment names already used in this discipline, for the description suggestions. */
  protected readonly assessments = computed(() => this.gradebook().columns.filter(Boolean));

  /** Points the selected student can still receive, or null when no student is selected. */
  protected readonly remaining = computed(() => {
    const studentId = this.gradeValue().studentId;
    if (studentId == null) return null;
    const total = this.gradebook().rows.find((row) => row.studentId === studentId)?.total ?? 0;
    return Math.max(0, this.maxTotal() - total);
  });

  /** Rule violations that the field validators can't express. */
  protected readonly gradeIssue = computed(() => {
    const { studentId, grade, description } = this.gradeValue();
    if (studentId == null) return null;

    const key = this.assessmentKey(description);
    if (key) {
      const row = this.gradebook().rows.find((candidate) => candidate.studentId === studentId);
      if (row?.cells.has(key)) {
        return `Este estudante já possui a nota "${description!.trim()}". Use outra descrição.`;
      }
    }

    const remaining = this.remaining() ?? 0;
    if (grade != null && grade > remaining + EPSILON) {
      return remaining <= EPSILON
        ? 'Este estudante já atingiu a nota final da disciplina.'
        : 'A soma das notas ultrapassa a nota final da disciplina.';
    }
    return null;
  });

  constructor() {
    effect((onCleanup) => {
      const routeId = this.id();
      const requests = new Subscription();
      this.requests = requests;
      this.discipline.set(null);
      this.grades.set([]);
      this.students.set([]);
      this.saving.set(false);
      this.closeAction();
      this.loadDiscipline(routeId);
      onCleanup(() => requests.unsubscribe());
    });
  }

  protected columnKey(column: string): string {
    return this.assessmentKey(column);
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
    this.loadingGradebook.set(true);
    this.gradebookFailed.set(false);
    this.gradebookRequest = forkJoin({
      students: this.studentService.findAll(),
      grades: this.gradeService.findAll({ disciplineId }),
    }).subscribe({
      next: ({ students, grades }) => {
        this.students.set([...students].sort((a, b) => this.collator.compare(a.name, b.name)));
        this.grades.set(grades);
        this.loadingGradebook.set(false);
      },
      error: () => {
        this.gradebookFailed.set(true);
        this.loadingGradebook.set(false);
      },
    });
    this.requests.add(this.gradebookRequest);
  }

  protected openGrade(studentId: number | null = null): void {
    this.closeAction();
    this.action.set('grade');
    this.gradeForm.controls.studentId.setValue(studentId);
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
    this.gradeForm.reset();
    this.studentForm.reset();
    this.selectedCsv.set(null);
    this.importedStudents.set(null);
    this.addedStudents.set([]);
  }

  protected saveGrade(disciplineId: number): void {
    const { studentId, grade, description } = this.gradeForm.getRawValue();
    if (
      this.gradeForm.invalid ||
      this.gradeIssue() ||
      this.saving() ||
      studentId === null ||
      grade === null
    ) {
      return;
    }

    this.saving.set(true);
    this.actionFailed.set(false);
    this.requests.add(this.gradeService.create({
      disciplineId,
      studentId,
      grade,
      description: description.trim(),
    }).subscribe({
      next: () => {
        this.saving.set(false);
        this.closeAction();
        this.loadGradebook(disciplineId);
      },
      error: () => {
        this.saving.set(false);
        this.actionFailed.set(true);
      },
    }));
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
    this.requests.add(this.studentService.create({ name: name.trim(), ra: ra.trim() }).subscribe({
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

  private assessmentKey(description: string | null | undefined): string {
    return (description ?? '').trim().toLocaleLowerCase();
  }
}
