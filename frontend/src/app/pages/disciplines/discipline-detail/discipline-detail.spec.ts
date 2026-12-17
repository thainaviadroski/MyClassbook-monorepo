import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { API_BASE_URL } from '../../../services/api.config';
import { DisciplineDetail } from './discipline-detail';

describe('DisciplineDetail', () => {
  let fixture: ComponentFixture<DisciplineDetail>;
  let http: HttpTestingController;
  let page: HTMLElement;

  const caps = { finalGrade: 10, examGrade: 4, academicWorksGrade: 6 };
  const discipline = {
    id: 7,
    discipline: 'Cálculo',
    course: 'Matemática',
    courseId: 3,
    codClass: 'T1',
    academicTerm: '2026/2',
    duration: 'SEMESTER',
    recoveryGrade: 10,
    gradeDistributions: [
      { id: 1, period: 1, periodType: 'BIMONTHLY', ...caps },
      { id: 2, period: 2, periodType: 'BIMONTHLY', finalGrade: 10, examGrade: 6, academicWorksGrade: 4 },
    ],
  };
  const ana = { id: 11, name: 'Ana', ra: '001' };
  const bruno = { id: 12, name: 'Bruno', ra: '002' };
  const carla = { id: 13, name: 'Carla', ra: '003' };
  const studentsUrl = '/api/disciplines/7/students';
  const gradesUrl = '/api/grades?disciplineId=7';
  const finalGradesUrl = '/api/disciplines/7/final-grades';

  function grade(
    id: number,
    value: number,
    description: string,
    studentId = 11,
    studentName = 'Ana',
    type: string | null = description.trim().toLowerCase() === 'prova' ? 'EXAM' : 'ASSIGNMENT',
    period: number | null = 1,
    weightedGrade = type === 'EXAM' || type === null ? Math.ceil(value * 4 - 1e-9) / 10 : value,
  ) {
    return {
      id,
      studentId,
      studentName,
      disciplineId: 7,
      grade: value,
      type,
      period,
      weightedGrade,
      description,
      created: `2026-11-0${(id % 9) + 1}T10:00:00Z`,
    };
  }

  /** An ASSIGNMENT with a formula; weightedGrade is the formula's result, as the API returns it. */
  function formulaWork(
    id: number,
    value: number,
    description: string,
    weightedGrade: number,
    formula = 'grade / 10 * 2',
    studentId = 11,
    studentName = 'Ana',
    period = 1,
  ) {
    return { ...grade(id, value, description, studentId, studentName, 'ASSIGNMENT', period, weightedGrade), formula };
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DisciplineDetail],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: '/api' },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DisciplineDetail);
    page = fixture.nativeElement;
    fixture.componentRef.setInput('id', '7');
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function findButton(label: string): HTMLButtonElement | undefined {
    return Array.from(page.querySelectorAll('button')).find(
      (candidate) => candidate.textContent?.trim() === label || candidate.getAttribute('aria-label') === label,
    );
  }

  function clickButton(label: string): void {
    const button = findButton(label);
    expect(button).withContext(label).toBeDefined();
    button!.click();
    fixture.detectChanges();
  }

  function type(selector: string, value: string): void {
    const input = page.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function cellInput(): HTMLInputElement | null {
    return page.querySelector<HTMLInputElement>('td input');
  }

  function press(key: string): void {
    cellInput()!.dispatchEvent(new KeyboardEvent('keydown', { key }));
    fixture.detectChanges();
  }

  /** Opens a cell, types a value and presses Enter. */
  function fillCell(student: string, column: string, value: string): void {
    clickButton(`Editar nota de ${student} em ${column}`);
    type('td input', value);
    press('Enter');
  }

  function flushGradebook(students: unknown[] = [ana], grades: unknown[] = [], finalGrades: unknown[] = []): void {
    http.expectOne(studentsUrl).flush(students);
    http.expectOne(gradesUrl).flush(grades);
    http.expectOne(finalGradesUrl).flush(finalGrades);
    fixture.detectChanges();
  }

  function load(students: unknown[] = [ana], grades: unknown[] = [], limits: object = caps, finalGrades: unknown[] = []): void {
    http.expectOne('/api/disciplines/7').flush({
      ...discipline,
      gradeDistributions: [{ ...discipline.gradeDistributions[0], ...limits }, discipline.gradeDistributions[1]],
    });
    flushGradebook(students, grades, finalGrades);
  }

  function headers(): (string | undefined)[] {
    return Array.from(page.querySelectorAll('thead th')).map((th) => th.childNodes[0]?.textContent?.trim());
  }

  /** Message under the cell being edited, if any. */
  function cellIssue(): string | null {
    return page.querySelector('td [role="alert"]')?.textContent?.trim() ?? null;
  }

  /** Text next to the cell editor, where the "Valor" preview shows. */
  function editorText(): string {
    return cellInput()!.parentElement!.textContent ?? '';
  }

  function rowTexts(): (string | undefined)[][] {
    return Array.from(page.querySelectorAll('tbody tr')).map((tr) =>
      Array.from(tr.querySelectorAll<HTMLElement>('th, td')).map((cell) =>
        cell.innerText.replace(/\s+/g, ' ').trim(),
      ),
    );
  }

  it('loads the current discipline and cancels the previous gradebook requests on navigation', () => {
    http.expectOne('/api/disciplines/7').flush(discipline);
    fixture.detectChanges();
    expect(page.querySelector('h1')?.textContent).toBe('Cálculo');
    expect(page.querySelector('header a')?.getAttribute('href')).toBe('/courses/3');
    expect(page.querySelector('dl')?.textContent).toContain('Semestral');
    const previousStudents = http.expectOne(studentsUrl);
    const previousGrades = http.expectOne(gradesUrl);
    const previousFinalGrades = http.expectOne(finalGradesUrl);

    fixture.componentRef.setInput('id', '8');
    fixture.detectChanges();
    expect(previousStudents.cancelled).toBeTrue();
    expect(previousGrades.cancelled).toBeTrue();
    expect(previousFinalGrades.cancelled).toBeTrue();
    expect(page.querySelector('h1')).toBeNull();
    http.expectOne('/api/disciplines/8').flush({ ...discipline, id: 8, discipline: 'Álgebra' });
    http.expectOne('/api/disciplines/8/students').flush([]);
    http.expectOne('/api/grades?disciplineId=8').flush([]);
    http.expectOne('/api/disciplines/8/final-grades').flush([]);
    fixture.detectChanges();
    expect(page.querySelector('h1')?.textContent).toBe('Álgebra');
    expect(page.textContent).toContain('Nenhum estudante cadastrado');
  });

  it('shows the exam column first, then one column per academic work, with subtotals', () => {
    load([carla, bruno, ana], [
      grade(1, 7.5, 'Prova'),
      grade(2, 2.5, 'Seminário'),
      grade(3, 10, 'prova ', 12, 'Bruno'),
    ]);

    // The exam cell shows the raw score and the API's weighted contribution.
    expect(headers()).toEqual(['Estudante', 'Prova', 'Seminário', 'Trabalhos', 'Total']);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '7.50 Valor: 3.0', '2.50', '2.50', '5.5 EXAME'],
      ['Bruno RA 002', '10.00 Valor: 4.0', '—', '0.00', '4.0 EXAME'],
      ['Carla RA 003', '—', '—', '0.00', '0.0 REPROVADO'],
    ]);
  });

  it('places grades by their type, falling back to the "Prova" description for untyped grades', () => {
    load([ana, bruno, carla], [
      grade(1, 7.5, 'Prova final', 11, 'Ana', 'EXAM'),
      grade(2, 1, 'Prova', 12, 'Bruno', 'ASSIGNMENT'),
      grade(3, 5, 'Prova', 13, 'Carla', null),
    ]);

    expect(headers()).toEqual(['Estudante', 'Prova', 'Prova', 'Trabalhos', 'Total']);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '7.50 Valor: 3.0', '—', '0.00', '3.0 REPROVADO'],
      ['Bruno RA 002', '—', '1.00', '1.00', '1.0 REPROVADO'],
      ['Carla RA 003', '5.00 Valor: 2.0', '—', '0.00', '2.0 REPROVADO'],
    ]);
  });

  it('always shows the exam column, even before any grade exists', () => {
    load([ana, bruno]);
    expect(headers()).toEqual(['Estudante', 'Prova', 'Trabalhos', 'Total']);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '—', '0.00', '0.0 REPROVADO'],
      ['Bruno RA 002', '—', '0.00', '0.0 REPROVADO'],
    ]);
  });

  it('labels the period total as APROVADO from 7, EXAME from 3.9 and REPROVADO below', () => {
    const result = (studentId: number, finalGrade: number) =>
      ({ studentId, periods: [{ period: 1, finalGrade }], average: finalGrade, recoveryRequired: false, recoveryGrade: null, finalGrade });
    load([ana, bruno, carla], [], caps, [result(11, 7), result(12, 3.9), result(13, 3.8)]);
    expect(rowTexts().map((row) => row.at(-1))).toEqual(['7.0 APROVADO', '3.9 EXAME', '3.8 REPROVADO']);
  });

  it('offers a retry when students or grades fail to load', () => {
    http.expectOne('/api/disciplines/7').flush(discipline);
    const failedGrades = http.expectOne(gradesUrl);
    http.expectOne(finalGradesUrl).flush([]);
    http.expectOne(studentsUrl).flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(failedGrades.cancelled).toBeTrue();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Não foi possível carregar os estudantes e as notas');

    clickButton('Tentar novamente');
    flushGradebook([ana]);
    expect(rowTexts()[0][0]).toBe('Ana RA 001');
  });

  it('creates the exam grade from its cell and moves to the next student', () => {
    load([ana, bruno]);
    fillCell('Ana', 'Prova', '0');

    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({ disciplineId: 7, studentId: 11, period: 1, grade: 0, type: 'EXAM', description: 'Prova' });
    expect(cellInput()?.getAttribute('aria-label')).toBe('Nota de Bruno em Prova');

    create.flush(grade(20, 0, 'Prova'));
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    press('Escape');
    expect(cellInput()).toBeNull();
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '0.00 Valor: 0.0', '0.00', '0.0 REPROVADO']);
  });

  it('accepts a decimal comma', () => {
    load([ana], [], { ...caps, examGrade: 10 });
    fillCell('Ana', 'Prova', '3,5');
    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body.grade).toBe(3.5);
    create.flush(grade(20, 3.5, 'Prova', 11, 'Ana', 'EXAM', 1, 3.5));
    http.expectOne(finalGradesUrl).flush([]);
  });

  it('sends the raw exam score and previews the rounded-up contribution', () => {
    load([ana], [grade(1, 2, 'Seminário')], { ...caps, examGrade: 6, academicWorksGrade: 4 });
    clickButton('Editar nota de Ana em Prova');
    type('td input', '8.01');
    // Preview of the calculated value while typing.
    expect(cellInput()!.parentElement!.textContent).toContain('Valor: 4.9');
    press('Enter');

    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({ disciplineId: 7, studentId: 11, period: 1, grade: 8.01, type: 'EXAM', description: 'Prova' });
    create.flush(grade(20, 8.01, 'Prova', 11, 'Ana', 'EXAM', 1, 4.9));
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '8.01 Valor: 4.9', '2.00', '2.00', '6.9 EXAME']);
  });

  it('takes exam scores from 0 to 10', () => {
    load();
    fillCell('Ana', 'Prova', '10.5');
    expect(page.querySelector('td [role="alert"]')?.textContent).toContain('A nota da prova vai de 0 a 10.00');
    expect(cellInput()?.getAttribute('aria-invalid')).toBe('true');

    type('td input', '10');
    press('Enter');
    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body.grade).toBe(10);
    create.flush(grade(20, 10, 'Prova'));
    http.expectOne(finalGradesUrl).flush([]);
  });

  it('shows only the selected period and creates grades in that period', () => {
    load([ana], [grade(1, 4, 'Seminário'), grade(2, 1, 'Projeto', 11, 'Ana', 'PROJECT', 2)]);
    expect(headers()).toContain('Seminário');
    clickButton('2º Bimestre');
    expect(headers()).not.toContain('Seminário');
    expect(headers()).toContain('Projeto');
    fillCell('Ana', 'Prova', '5');
    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({ disciplineId: 7, studentId: 11, period: 2, grade: 5, type: 'EXAM', description: 'Prova' });
    create.flush(grade(20, 5, 'Prova', 11, 'Ana', 'EXAM', 2, 3));
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0][1]).toBe('5.00 Valor: 3.0');
    clickButton('1º Bimestre');
    expect(rowTexts()[0][1]).toBe('—');
  });

  it('creates a work column and caps the sum of the works', () => {
    load([ana], [grade(1, 5, 'Seminário')]);
    clickButton('Nova coluna de trabalho');
    type('input[formControlName="name"]', ' Relatório ');
    clickButton('Criar coluna');

    expect(headers()).toEqual(['Estudante', 'Prova', 'Seminário', 'Relatório', 'Trabalhos', 'Total']);
    expect(cellInput()?.getAttribute('aria-label')).toBe('Nota de Ana em Relatório');

    type('td input', '2');
    press('Enter');
    expect(page.querySelector('td [role="alert"]')?.textContent).toContain('A soma dos trabalhos não pode passar de 6.00');

    type('td input', '1');
    press('Enter');
    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({
      disciplineId: 7,
      studentId: 11,
      period: 1,
      grade: 1,
      type: 'ASSIGNMENT',
      description: 'Relatório',
    });
    create.flush(grade(2, 1, 'Relatório'));
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '5.00', '1.00', '6.00', '6.0 EXAME']);
  });

  describe('academic work formulas', () => {
    it('counts a work with a formula by its weightedGrade and one without by the value typed', () => {
      // Without a formula weightedGrade is rounded up (0.25 → 0.3), so the value typed is what counts.
      load([ana], [
        grade(1, 0.25, 'Seminário', 11, 'Ana', 'ASSIGNMENT', 1, 0.3),
        formulaWork(2, 8, 'Relatório', 1.6),
      ]);
      expect(headers()).toEqual(['Estudante', 'Prova', 'Seminário', 'Relatório', 'Trabalhos', 'Total']);
      expect(page.querySelector('thead')?.textContent).toContain('Trabalho · grade / 10 * 2');
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '0.25', '8.00 Valor: 1.6', '1.85', '1.9 REPROVADO']);
    });

    it('uses the formula results to work out the points still available for other works', () => {
      load([ana], [grade(1, 2, 'Seminário'), formulaWork(2, 8, 'Relatório', 1.6)]);
      // Works limit 6 minus the 1.6 points of Relatório.
      fillCell('Ana', 'Seminário', '4.5');
      expect(cellIssue()).toContain('Disponível: 4.40');
      http.expectNone({ method: 'PATCH', url: '/api/grades/1' });

      type('td input', '4.4');
      expect(cellIssue()).toBeNull();
      press('Enter');
      const update = http.expectOne({ method: 'PATCH', url: '/api/grades/1' });
      expect(update.request.body).toEqual({ grade: 4.4 });
      update.flush(grade(1, 4.4, 'Seminário'));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '4.40', '8.00 Valor: 1.6', '6.00', '6.0 EXAME']);
    });

    it('takes the value typed from 0 to 10 and previews its result while editing', () => {
      load([ana], [formulaWork(2, 8, 'Relatório', 1.6)]);
      clickButton('Editar nota de Ana em Relatório');
      expect(cellInput()!.placeholder).toBe('até 10.00');

      type('td input', '9');
      expect(cellIssue()).toBeNull();
      expect(editorText()).toContain('Valor: 1.8');

      type('td input', '10.5');
      expect(cellIssue()).toContain('A nota vai de 0 a 10.00');
      expect(editorText()).not.toContain('Valor');
      press('Escape');
    });

    it('keeps the formula when the value of a work changes', () => {
      load([ana], [formulaWork(2, 8, 'Relatório', 1.6)]);
      fillCell('Ana', 'Relatório', '9');

      const update = http.expectOne({ method: 'PATCH', url: '/api/grades/2' });
      expect(update.request.body).toEqual({ grade: 9 });
      update.flush(formulaWork(2, 9, 'Relatório', 1.8));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '9.00 Valor: 1.8', '1.80', '1.8 REPROVADO']);
    });

    it('rejects a value whose formula result exceeds the points still available', () => {
      load([ana], [grade(1, 5, 'Seminário'), formulaWork(2, 2, 'Relatório', 0.6, 'grade * 0.3')]);
      // 1 point left: 4 × 0.3 = 1.2 does not fit, 3 × 0.3 = 0.9 does.
      fillCell('Ana', 'Relatório', '4');
      expect(cellIssue()).toContain('Pela fórmula, essa nota vale 1.20');
      expect(cellIssue()).toContain('Disponível: 1.00');
      http.expectNone({ method: 'PATCH', url: '/api/grades/2' });

      type('td input', '3');
      expect(cellIssue()).toBeNull();
      expect(editorText()).toContain('Valor: 0.9');
      press('Escape');
    });

    it('rejects a value whose formula result is negative', () => {
      load([ana], [formulaWork(2, 8, 'Relatório', 3, 'grade - 5')]);
      fillCell('Ana', 'Relatório', '4');
      expect(cellIssue()).toBe('Pela fórmula, essa nota vale menos que 0.');
      http.expectNone({ method: 'PATCH', url: '/api/grades/2' });
      press('Escape');
    });

    it('evaluates formulas with the limits of the selected period', () => {
      const formula = 'grade / 10 * academicWorksGrade';
      load([ana], [
        formulaWork(2, 5, 'Relatório', 3, formula),
        formulaWork(3, 5, 'Relatório', 2, formula, 11, 'Ana', 2),
      ]);
      // Period 1: academicWorksGrade 6.
      clickButton('Editar nota de Ana em Relatório');
      type('td input', '10');
      expect(editorText()).toContain('Valor: 6.0');
      press('Escape');

      // Period 2: academicWorksGrade 4.
      clickButton('2º Bimestre');
      clickButton('Editar nota de Ana em Relatório');
      type('td input', '10');
      expect(editorText()).toContain('Valor: 4.0');
      press('Escape');
    });

    it('sends the column formula when creating the grade of another student', () => {
      load([ana, bruno], [formulaWork(2, 8, 'Relatório', 1.6)]);
      clickButton('Editar nota de Bruno em Relatório');
      type('td input', '5');
      expect(editorText()).toContain('Valor: 1.0');
      press('Enter');

      const create = http.expectOne({ method: 'POST', url: '/api/grades' });
      expect(create.request.body).toEqual({
        disciplineId: 7,
        studentId: 12,
        period: 1,
        grade: 5,
        type: 'ASSIGNMENT',
        description: 'Relatório',
        formula: 'grade / 10 * 2',
      });
      create.flush(formulaWork(3, 5, 'Relatório', 1, 'grade / 10 * 2', 12, 'Bruno'));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[1]).toEqual(['Bruno RA 002', '—', '5.00 Valor: 1.0', '1.00', '1.0 REPROVADO']);
    });

    it('creates a work column with a formula, checked as it is typed', () => {
      load([ana]);
      clickButton('Nova coluna de trabalho');
      expect(page.querySelector('#column-formula-help')?.textContent)
        .toContain('academicWorksGrade = 6.00');
      type('input[formControlName="name"]', 'Relatório');

      type('input[formControlName="formula"]', 'nota / 10');
      expect(page.querySelector('#discipline-action')?.textContent)
        .toContain("Fórmula inválida. Invalid formula: Unknown variable 'nota'");
      expect(findButton('Criar coluna')!.disabled).toBeTrue();

      type('input[formControlName="formula"]', 'grade / (examGrade - 4)');
      expect(page.querySelector('#discipline-action')?.textContent).toContain('Formula divides by zero');
      expect(findButton('Criar coluna')!.disabled).toBeTrue();

      type('input[formControlName="formula"]', ' grade / 10 * 2 ');
      expect(findButton('Criar coluna')!.disabled).toBeFalse();
      clickButton('Criar coluna');

      expect(page.querySelector('thead')?.textContent).toContain('Trabalho · grade / 10 * 2');
      expect(cellInput()?.getAttribute('aria-label')).toBe('Nota de Ana em Relatório');
      type('td input', '8');
      expect(editorText()).toContain('Valor: 1.6');
      press('Enter');

      const create = http.expectOne({ method: 'POST', url: '/api/grades' });
      expect(create.request.body).toEqual({
        disciplineId: 7,
        studentId: 11,
        period: 1,
        grade: 8,
        type: 'ASSIGNMENT',
        description: 'Relatório',
        formula: 'grade / 10 * 2',
      });
      create.flush(formulaWork(2, 8, 'Relatório', 1.6));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '8.00 Valor: 1.6', '1.60', '1.6 REPROVADO']);
    });

    it('shows the reason the API gives for rejecting a work with a formula', () => {
      load([ana], [formulaWork(2, 8, 'Relatório', 1.6)]);
      fillCell('Ana', 'Relatório', '9');
      const message = 'Grade exceeds the period limit: academic works of period 1 would total 6.2 '
        + 'but academicWorksGrade is 6.00; at most 0.40 points still fit';
      http.expectOne({ method: 'PATCH', url: '/api/grades/2' }).flush(
        { status: 422, message },
        { status: 422, statusText: 'Unprocessable Entity' },
      );
      fixture.detectChanges();
      expect(page.querySelector('#cell-error')?.textContent)
        .toContain(`Não foi possível salvar a nota de Ana em "Relatório". ${message}`);
      expect(rowTexts()[0][2]).toBe('8.00 Valor: 1.6');
    });
  });

  describe('composite works', () => {
    const workFormula = 'grade / 10 * academicWorksGrade';
    const config = {
      writtenWeight: 0.6,
      presentationWeight: 0.4,
      requirementMode: 'WRITTEN_REQUIRED_ONLY',
      missingPartPolicy: 'REDISTRIBUTE_TO_PRESENT',
      zeroCountsAsMissing: false,
    };

    /**
     * A "Seminário" with a written part and a presentation, as the API returns it: grade is the score
     * calculated from both, weightedGrade the formula's result with academicWorksGrade 6.
     */
    function compositeWork(
      id: number,
      written: number | null,
      presentation: number | null,
      workConfig: object,
      value: number,
      outcome = 'WEIGHTED',
      studentId = 11,
      studentName = 'Ana',
    ) {
      const settings = { ...config, ...workConfig };
      const effective = outcome.startsWith('ZEROED')
        ? [0, 0]
        : outcome === 'OPTIONAL_MISSING_REDISTRIBUTED'
          ? (written === null ? [0, 1] : [1, 0])
          : [settings.writtenWeight, settings.presentationWeight];
      return {
        ...formulaWork(id, value, 'Seminário', Math.ceil(value * 6 - 1e-9) / 10, workFormula, studentId, studentName),
        composition: {
          writtenScore: written,
          presentationScore: presentation,
          ...settings,
          outcome,
          effectiveWrittenWeight: effective[0],
          effectivePresentationWeight: effective[1],
          weightsNormalized: false,
          reason: 'Weighted average of the written part and the presentation',
        },
      };
    }

    /** The body the page sends: the column's settings plus both scores. */
    const composition = (writtenScore: number | null, presentationScore: number | null, settings: object = config) =>
      ({ writtenScore, presentationScore, ...settings });

    function part(name: 'Escrita' | 'Apresentação', student = 'Ana'): HTMLInputElement | null {
      return page.querySelector<HTMLInputElement>(`input[aria-label="${name} de ${student} em Seminário"]`);
    }

    function typeIn(input: HTMLInputElement, value: string): void {
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    }

    function pressIn(input: HTMLInputElement, key: string): void {
      input.dispatchEvent(new KeyboardEvent('keydown', { key }));
      fixture.detectChanges();
    }

    function select(selector: string, value: string): void {
      const element = page.querySelector<HTMLSelectElement>(selector)!;
      element.value = value;
      element.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    }

    /** Text of the parts of an element, one space apart. */
    function text(node: Node | null): string {
      if (!node) return '';
      const parts = node instanceof Element
        ? Array.from(node.childNodes).map((child) => text(child))
        : node.nodeType === Node.TEXT_NODE ? [node.textContent ?? ''] : [];
      return parts.join(' ').replace(/\s+/g, ' ').trim();
    }

    function preview(): string {
      return text(page.querySelector('#composite-preview'));
    }

    it('shows the written part, the presentation and the grade in sub-columns', () => {
      load([ana, bruno], [
        compositeWork(1, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED'),
        compositeWork(2, null, 9, config, 0, 'ZEROED_REQUIRED_MISSING', 12, 'Bruno'),
      ]);

      expect(headers()).toEqual(['Estudante', 'Prova', 'Seminário', 'Trabalhos', 'Total', 'Escrita', 'Apresentação', 'Nota']);
      expect(page.querySelector('thead th[colspan="3"]')).not.toBeNull();
      expect(page.querySelector('thead th')!.getAttribute('rowspan')).toBe('2');
      const settings = findButton('Configurar Seminário')!;
      expect(settings.title).toBe('Escrita 60% · Apresentação 40% · Escrita obrigatória · Redistribui · fórmula');

      expect(rowTexts()).toEqual([
        ['Ana RA 001', '—', '8.00', '—', '8.00 Valor: 4.8 peso redistribuído', '4.80', '4.8 EXAME'],
        ['Bruno RA 002', '—', '—', '9.00', '0.00 Valor: 0.0 zerada', '0.00', '0.0 REPROVADO'],
      ]);
      // "—" (not done) is not "0.00", and says which part is missing.
      expect(findButton('Editar apresentação de Ana em Seminário')!.querySelector('[title]')?.getAttribute('title')).toBe('Não apresentada');
      expect(findButton('Editar escrita de Bruno em Seminário')!.querySelector('[title]')?.getAttribute('title')).toBe('Não entregue');

      const zeroed = Array.from(page.querySelectorAll<HTMLElement>('tbody span[title]'))
        .find((badge) => badge.textContent?.trim() === 'zerada')!;
      expect(zeroed.className).toContain('bg-red-100');
      expect(zeroed.title).toBe('Zerada: etapa obrigatória não realizada. Pesos efetivos: escrita 0% · apresentação 0%');
      expect(page.querySelector('thead')?.textContent).not.toContain('Configuração diferente entre alunos');
    });

    it('warns when the grades of a column have different settings', () => {
      load([ana, bruno], [
        compositeWork(1, 8, 6, config, 7.2),
        compositeWork(2, 8, 6, { writtenWeight: 0.5, presentationWeight: 0.5 }, 7, 'WEIGHTED', 12, 'Bruno'),
      ]);
      expect(page.querySelector('thead')?.textContent).toContain('Configuração diferente entre alunos');
      // The column takes the settings of its most recent grade.
      expect(findButton('Configurar Seminário')!.title).toContain('Escrita 50% · Apresentação 50%');
    });

    it('opens both parts on click and previews the grade while typing', () => {
      load([ana], [compositeWork(1, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED')]);
      clickButton('Editar apresentação de Ana em Seminário');

      expect(part('Escrita')!.value).toBe('8');
      expect(part('Apresentação')!.value).toBe('');
      expect(part('Apresentação')!.placeholder).toBe('não apresentada');
      expect(part('Escrita')!.placeholder).toBe('não entregue');
      expect(preview()).toBe('8.00 Valor: 4.8 Etapa opcional não realizada (peso redistribuído)');

      typeIn(part('Apresentação')!, '6');
      expect(preview()).toBe('7.20 Valor: 4.4 Média ponderada');

      typeIn(part('Escrita')!, '');
      expect(preview()).toBe('0.00 Valor: 0.0 Zerada: etapa obrigatória não realizada');

      typeIn(part('Escrita')!, '10,5');
      expect(cellIssue()).toBe('A nota da escrita vai de 0 a 10.');
      pressIn(part('Escrita')!, 'Enter');
      http.expectNone({ method: 'PATCH', url: '/api/grades/1' });

      pressIn(part('Escrita')!, 'Escape');
      expect(part('Escrita')).toBeNull();
    });

    it('checks the calculated grade against the points still available', () => {
      load([ana], [grade(1, 5, 'Relatório'), compositeWork(2, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED')]);
      clickButton('Editar nota de Ana em Seminário');
      // Works limit 6 minus the 5 points of Relatório: 8 → 4.8 points don't fit, 1 → 0.6 does.
      typeIn(part('Escrita')!, '8');
      expect(cellIssue()).toContain('Pela fórmula, a nota 8.00 vale 4.80');
      expect(cellIssue()).toContain('Disponível: 1.00');
      typeIn(part('Escrita')!, '1');
      expect(cellIssue()).toBeNull();
      pressIn(part('Escrita')!, 'Escape');
    });

    it('updates an existing grade with its whole composition', () => {
      load([ana], [compositeWork(1, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED')]);
      clickButton('Editar apresentação de Ana em Seminário');
      typeIn(part('Apresentação')!, '6');
      pressIn(part('Apresentação')!, 'Enter');

      const update = http.expectOne({ method: 'PATCH', url: '/api/grades/1' });
      expect(update.request.body).toEqual({ composition: composition(8, 6) });
      update.flush(compositeWork(1, 8, 6, config, 7.2));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '8.00', '6.00', '7.20 Valor: 4.4', '4.40', '4.4 EXAME']);
    });

    it('creates a new grade with the composition and the column formula, never a grade', () => {
      load([ana, bruno], [compositeWork(1, 8, 6, config, 7.2)]);
      clickButton('Editar escrita de Bruno em Seminário');
      typeIn(part('Escrita', 'Bruno')!, '7,5');
      pressIn(part('Escrita', 'Bruno')!, 'Enter');

      const create = http.expectOne({ method: 'POST', url: '/api/grades' });
      expect(create.request.body).toEqual({
        disciplineId: 7,
        studentId: 12,
        period: 1,
        type: 'ASSIGNMENT',
        description: 'Seminário',
        formula: workFormula,
        composition: composition(7.5, null),
      });
      expect(create.request.body.grade).toBeUndefined();
      create.flush(compositeWork(2, 7.5, null, config, 7.5, 'OPTIONAL_MISSING_REDISTRIBUTED', 12, 'Bruno'));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[1]).toEqual(['Bruno RA 002', '—', '7.50', '—', '7.50 Valor: 4.5 peso redistribuído', '4.50', '4.5 EXAME']);
    });

    it('deletes the grade when both parts are cleared, and sends nothing for an empty new one', () => {
      load([ana, bruno], [compositeWork(1, 8, 6, config, 7.2)]);
      clickButton('Editar escrita de Bruno em Seminário');
      pressIn(part('Escrita', 'Bruno')!, 'Enter');
      http.expectNone({ method: 'POST', url: '/api/grades' });

      clickButton('Editar escrita de Ana em Seminário');
      typeIn(part('Escrita')!, '');
      typeIn(part('Apresentação')!, '');
      expect(preview()).toBe('Sem as duas etapas: a nota será apagada');
      pressIn(part('Escrita')!, 'Enter');
      http.expectOne({ method: 'DELETE', url: '/api/grades/1' }).flush(null);
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(headers()).not.toContain('Seminário');
    });

    it('shows the reason the API gives for rejecting a composite grade', () => {
      load([ana], [compositeWork(1, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED')]);
      clickButton('Editar escrita de Ana em Seminário');
      typeIn(part('Escrita')!, '9');
      pressIn(part('Escrita')!, 'Enter');
      const message = 'missingPartPolicy does not apply to BOTH_REQUIRED';
      http.expectOne({ method: 'PATCH', url: '/api/grades/1' }).flush(
        { status: 422, message },
        { status: 422, statusText: 'Unprocessable Entity' },
      );
      fixture.detectChanges();
      expect(page.querySelector('#cell-error')?.textContent)
        .toContain(`Não foi possível salvar a nota de Ana em "Seminário". ${message}`);
      expect(rowTexts()[0][2]).toBe('8.00');
    });

    it('creates a written + presentation column with a suggested formula', () => {
      load([ana]);
      clickButton('Nova coluna de trabalho');
      type('input[formControlName="name"]', 'Seminário');
      expect(page.querySelector('input[formControlName="writtenWeight"]')).toBeNull();

      page.querySelector<HTMLInputElement>('input[value="composite"]')!.click();
      fixture.detectChanges();
      expect(page.querySelector<HTMLInputElement>('input[formControlName="formula"]')!.value).toBe(workFormula);
      expect(page.querySelector<HTMLInputElement>('input[formControlName="writtenWeight"]')!.value).toBe('0.6');
      expect(page.querySelector('select[formControlName="missingPartPolicy"]')).not.toBeNull();
      expect(page.querySelector('#discipline-action')?.textContent).toContain('Pesos normalizados: 60% (escrita) / 40% (apresentação)');

      type('input[formControlName="writtenWeight"]', '3');
      type('input[formControlName="presentationWeight"]', '2');
      expect(page.querySelector('#discipline-action')?.textContent).toContain('Pesos normalizados: 60% (escrita) / 40% (apresentação)');
      type('input[formControlName="writtenWeight"]', '0');
      type('input[formControlName="presentationWeight"]', '0');
      expect(page.querySelector('#discipline-action')?.textContent).toContain('não podem ser os dois 0');
      expect(findButton('Criar coluna')!.disabled).toBeTrue();

      type('input[formControlName="writtenWeight"]', '0,7');
      type('input[formControlName="presentationWeight"]', '0,3');
      select('select[formControlName="requirementMode"]', 'BOTH_REQUIRED');
      expect(page.querySelector('select[formControlName="missingPartPolicy"]')).toBeNull();
      expect(findButton('Criar coluna')!.disabled).toBeFalse();
      clickButton('Criar coluna');

      expect(headers()).toEqual(['Estudante', 'Prova', 'Seminário', 'Trabalhos', 'Total', 'Escrita', 'Apresentação', 'Nota']);
      typeIn(part('Escrita')!, '8');
      typeIn(part('Apresentação')!, '6');
      expect(preview()).toBe('7.40 Valor: 4.5 Média ponderada');
      pressIn(part('Apresentação')!, 'Enter');

      const create = http.expectOne({ method: 'POST', url: '/api/grades' });
      const both = { writtenWeight: 0.7, presentationWeight: 0.3, requirementMode: 'BOTH_REQUIRED', zeroCountsAsMissing: false };
      expect(create.request.body).toEqual({
        disciplineId: 7,
        studentId: 11,
        period: 1,
        type: 'ASSIGNMENT',
        description: 'Seminário',
        formula: workFormula,
        composition: composition(8, 6, both),
      });
      create.flush(compositeWork(2, 8, 6, { ...both, missingPartPolicy: null }, 7.4));
      http.expectOne(finalGradesUrl).flush([]);
      fixture.detectChanges();
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '8.00', '6.00', '7.40 Valor: 4.5', '4.50', '4.5 EXAME']);
    });

    it('drops the suggested formula when going back to a single grade', () => {
      load([ana]);
      clickButton('Nova coluna de trabalho');
      page.querySelector<HTMLInputElement>('input[value="composite"]')!.click();
      fixture.detectChanges();
      page.querySelector<HTMLInputElement>('input[value="single"]')!.click();
      fixture.detectChanges();
      expect(page.querySelector<HTMLInputElement>('input[formControlName="formula"]')!.value).toBe('');
      expect(page.querySelector('input[formControlName="writtenWeight"]')).toBeNull();
    });

    it('updates the settings of every grade one at a time and reports the refusals', () => {
      const grades = [
        compositeWork(1, 8, null, config, 8, 'OPTIONAL_MISSING_REDISTRIBUTED'),
        compositeWork(2, 7, 9, config, 7.8, 'WEIGHTED', 12, 'Bruno'),
      ];
      load([ana, bruno], grades);
      clickButton('Configurar Seminário');
      const dialog = page.querySelector('app-work-config-modal dialog')!;
      expect(dialog.querySelector<HTMLInputElement>('input[formControlName="formula"]')!.value).toBe(workFormula);

      select('app-work-config-modal select[formControlName="missingPartPolicy"]', 'FIXED_WEIGHT');
      const previewRows = Array.from(dialog.querySelectorAll('#work-config-preview tbody tr')).map(text);
      expect(previewRows[0]).toContain('Ana 8.00 — 8.00 → 4.80');
      expect(previewRows[0]).toContain('Etapa opcional não realizada (conta 0 no peso)');
      expect(previewRows[1]).toContain('Bruno 7.00 9.00 7.80 → 7.80');
      expect(dialog.textContent).toContain('Notas recusadas mantêm a configuração anterior');

      clickButton('Atualizar 2 nota(s)');
      const fixed = { ...config, missingPartPolicy: 'FIXED_WEIGHT' };
      const first = http.expectOne({ method: 'PATCH', url: '/api/grades/1' });
      expect(first.request.body).toEqual({ composition: composition(8, null, fixed) });
      // The second request waits for the first one.
      http.expectNone({ method: 'PATCH', url: '/api/grades/2' });
      fixture.detectChanges();
      expect(dialog.querySelector('#work-config-progress')?.textContent).toContain('Atualizando 1/2…');
      expect(findButton('Atualizando…')!.disabled).toBeTrue();

      first.flush(compositeWork(1, 8, null, fixed, 4.8, 'OPTIONAL_MISSING_FIXED_WEIGHT'));
      const second = http.expectOne({ method: 'PATCH', url: '/api/grades/2' });
      expect(second.request.body).toEqual({ composition: composition(7, 9, fixed) });
      const message = 'Grade exceeds the period limit';
      second.flush({ status: 422, message }, { status: 422, statusText: 'Unprocessable Entity' });

      // Then the page reloads the grades and the final grades.
      flushGradebook([ana, bruno], [compositeWork(1, 8, null, fixed, 4.8, 'OPTIONAL_MISSING_FIXED_WEIGHT'), grades[1]]);
      const summary = dialog.querySelector('#work-config-summary')?.textContent?.replace(/\s+/g, ' ');
      expect(summary).toContain('1 de 2 atualizadas.');
      expect(summary).toContain(`Bruno: ${message}`);
      expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '8.00', '—', '4.80 Valor: 2.9 conta 0 no peso', '2.90', '2.9 REPROVADO']);

      clickButton('Fechar');
      expect(page.querySelector('app-work-config-modal')).toBeNull();
    });
  });

  it('rejects reserved or repeated column names', () => {
    load([ana], [grade(1, 2, 'Seminário')]);
    clickButton('Nova coluna de trabalho');

    type('input[formControlName="name"]', 'prova');
    expect(page.querySelector('#discipline-action')?.textContent).toContain('é a coluna da prova');
    expect(findButton('Criar coluna')!.disabled).toBeTrue();

    type('input[formControlName="name"]', 'SEMINÁRIO');
    expect(page.querySelector('#discipline-action')?.textContent).toContain('Já existe uma coluna');
    expect(findButton('Criar coluna')!.disabled).toBeTrue();
  });

  it('shows backend final grades and posts recovery without a regular period', () => {
    const anaResult = { studentId: 11, periods: [{ period: 1, finalGrade: 6 }], average: 6, recoveryRequired: true, recoveryGrade: null, finalGrade: 6 };
    const brunoResult = { studentId: 12, periods: [{ period: 1, finalGrade: 8 }], average: 8, recoveryRequired: false, recoveryGrade: null, finalGrade: 8 };
    load([ana, bruno], [], caps, [anaResult, brunoResult]);
    expect(rowTexts()[0].at(-1)).toBe('6.0 EXAME');
    clickButton('Recuperação e nota final');
    expect(headers()).toEqual(['Estudante', 'Recuperação', 'Média dos períodos', 'Nota final']);
    expect(findButton('Editar nota de Bruno em Recuperação')!.disabled).toBeTrue();
    expect(rowTexts()[1]).toEqual(['Bruno RA 002', 'Dispensado', '8.0', '8.0']);

    fillCell('Ana', 'Recuperação', '9');
    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({ disciplineId: 7, studentId: 11, grade: 9, type: 'RECOVERY', description: 'Recuperação' });
    create.flush(grade(20, 9, 'Recuperação', 11, 'Ana', 'RECOVERY', null));
    http.expectOne(finalGradesUrl).flush([{ ...anaResult, recoveryGrade: 9, finalGrade: 7.5 }, brunoResult]);
    fixture.detectChanges();
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '9.00', '6.0', '7.5']);
  });

  it('preserves a zero exam weight and lets the user clear an existing exam grade', () => {
    load([ana], [grade(1, 3, 'Prova', 11, 'Ana', 'EXAM', 1, 0)], { ...caps, examGrade: 0 });
    expect(rowTexts()[0][1]).toBe('3.00 Valor: 0.0');
    fillCell('Ana', 'Prova', '');
    http.expectOne({ method: 'DELETE', url: '/api/grades/1' }).flush(null);
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0][1]).toBe('—');
  });

  it('enforces a zero work limit for the selected period', () => {
    load([ana], [grade(1, 0, 'Seminário')], { ...caps, academicWorksGrade: 0 });
    fillCell('Ana', 'Seminário', '1');
    expect(page.querySelector('td [role="alert"]')?.textContent).toContain('Disponível: 0.00');
    http.expectNone('/api/grades/1');
  });

  it('updates a filled cell and deletes it when cleared', () => {
    load([ana], [grade(1, 7.5, 'Prova')]);

    clickButton('Editar nota de Ana em Prova');
    expect(cellInput()!.value).toBe('7.5');
    type('td input', '8');
    press('Enter');
    const update = http.expectOne({ method: 'PATCH', url: '/api/grades/1' });
    expect(update.request.body).toEqual({ grade: 8 });
    update.flush(grade(1, 8, 'Prova'));
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0][1]).toBe('8.00 Valor: 3.2');

    fillCell('Ana', 'Prova', '');
    http.expectOne({ method: 'DELETE', url: '/api/grades/1' }).flush(null);
    http.expectOne(finalGradesUrl).flush([]);
    fixture.detectChanges();
    expect(rowTexts()[0][1]).toBe('—');
  });

  it('cancels with Escape and skips unchanged values', () => {
    load([ana], [grade(1, 7.5, 'Prova')]);
    clickButton('Editar nota de Ana em Prova');
    type('td input', '1');
    press('Escape');
    expect(cellInput()).toBeNull();

    fillCell('Ana', 'Prova', '7,5');
    expect(rowTexts()[0][1]).toBe('7.50 Valor: 3.0');
  });

  it('reports a failed save', () => {
    load();
    fillCell('Ana', 'Prova', '2');
    http.expectOne({ method: 'POST', url: '/api/grades' }).flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(page.querySelector('#cell-error')?.textContent).toContain('Não foi possível salvar a nota de Ana em "Prova"');
    expect(rowTexts()[0][1]).toBe('—');
  });

  it('shows the reason the API gives for a rejected grade', () => {
    load();
    fillCell('Ana', 'Prova', '2');
    http.expectOne({ method: 'POST', url: '/api/grades' }).flush(
      { status: 400, message: 'Validation failed', fields: { type: 'não deve ser nulo' } },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();
    expect(page.querySelector('#cell-error')?.textContent).toContain('type: não deve ser nulo.');
  });

  it('leads with the CSV import when the discipline has no students', () => {
    load([]);

    expect(page.querySelector('#discipline-action-title')?.textContent).toContain('Importe os estudantes');
    expect(page.querySelector('[role="tab"][aria-selected="true"]')?.textContent?.trim()).toBe('Importar CSV');
    expect(page.querySelector('input[type="file"]')).not.toBeNull();
    expect(findButton('Nova coluna de trabalho')).toBeUndefined();
    expect(findButton('Fechar')).toBeUndefined();
    expect(page.querySelector('table[aria-busy]')).toBeNull();
  });

  it('keeps the CSV import closed when the discipline already has students', () => {
    load([ana]);
    expect(page.querySelector('input[type="file"]')).toBeNull();
    expect(findButton('Nova coluna de trabalho')).toBeDefined();
  });

  it('imports a CSV for the current discipline and reloads the gradebook', () => {
    load([]);
    const fileInput = page.querySelector<HTMLInputElement>('input[type="file"]')!;
    const files = new DataTransfer();
    files.items.add(new File(['name,ra\nAna,001'], 'estudantes.csv', { type: 'text/csv' }));
    fileInput.files = files.files;
    fileInput.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    clickButton('Importar arquivo');

    const upload = http.expectOne({ method: 'POST', url: '/api/students/import?disciplineId=7' });
    expect((upload.request.body.get('file') as File).name).toBe('estudantes.csv');
    upload.flush([ana]);
    flushGradebook([ana]);
    expect(page.querySelector('#discipline-action tbody')?.textContent).toContain('Ana');
    expect(page.querySelector('#discipline-action tbody')?.textContent).toContain('001');
    expect(page.querySelector('#gradebook-title')).not.toBeNull();
    expect(rowTexts().at(-1)?.[0]).toBe('Ana RA 001');

    clickButton('Importar outro arquivo');
    expect(page.querySelector('input[type="file"]')).not.toBeNull();
    expect(findButton('Importar arquivo')!.disabled).toBeTrue();
  });

  it('registers students manually, enrolls them in the discipline and shows them in the gradebook', () => {
    load([]);
    clickButton('Cadastro manual');

    type('input[formControlName="name"]', ' Ana ');
    type('input[formControlName="ra"]', '001');
    clickButton('Cadastrar estudante');

    const create = http.expectOne({ method: 'POST', url: '/api/students' });
    expect(create.request.body).toEqual({ name: 'Ana', ra: '001' });
    create.flush(ana);
    http.expectOne({ method: 'POST', url: '/api/disciplines/7/students/11' }).flush(ana);
    flushGradebook([ana]);

    expect(page.querySelector('#discipline-action')?.textContent).toContain('1 estudante(s) cadastrado(s)');
    expect(page.querySelector<HTMLInputElement>('input[formControlName="name"]')!.value).toBe('');
    expect(findButton('Cadastrar estudante')!.disabled).toBeTrue();
    expect(rowTexts()).toEqual([['Ana RA 001', '—', '0.00', '0.0 REPROVADO']]);
  });

  it('retries a failed enrollment using the student already created', () => {
    load();
    clickButton('Adicionar estudantes');
    clickButton('Cadastro manual');
    type('input[formControlName="name"]', 'Bruno');
    type('input[formControlName="ra"]', '002');
    clickButton('Cadastrar estudante');

    http.expectOne({ method: 'POST', url: '/api/students' }).flush(bruno);
    http.expectOne({ method: 'POST', url: '/api/disciplines/7/students/12' })
      .flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(page.querySelector('#discipline-action [role="alert"]')?.textContent).toContain('a matrícula falhou');

    clickButton('Cadastrar estudante');
    http.expectNone({ method: 'POST', url: '/api/students' });
    http.expectOne({ method: 'POST', url: '/api/disciplines/7/students/12' }).flush(bruno);
    flushGradebook([ana, bruno]);
    expect(rowTexts().at(-1)?.[0]).toBe('Bruno RA 002');
  });

  it('waits for pending grade writes before refreshing after an enrollment', () => {
    load([ana], [grade(1, 3, 'Prova')]);
    fillCell('Ana', 'Prova', '');
    const deletion = http.expectOne({ method: 'DELETE', url: '/api/grades/1' });

    clickButton('Adicionar estudantes');
    clickButton('Cadastro manual');
    type('input[formControlName="name"]', 'Bruno');
    type('input[formControlName="ra"]', '002');
    clickButton('Cadastrar estudante');
    http.expectOne({ method: 'POST', url: '/api/students' }).flush(bruno);
    http.expectOne({ method: 'POST', url: '/api/disciplines/7/students/12' }).flush(bruno);
    http.expectNone(gradesUrl);

    deletion.flush(null);
    flushGradebook([ana, bruno]);
    expect(rowTexts().slice(-2).map((row) => row[1])).toEqual(['—', '—']);
  });

  it('reports a failed manual registration', () => {
    load();
    clickButton('Adicionar estudantes');
    clickButton('Cadastro manual');
    type('input[formControlName="name"]', 'Ana');
    type('input[formControlName="ra"]', '001');
    clickButton('Cadastrar estudante');

    http.expectOne({ method: 'POST', url: '/api/students' }).flush(null, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(page.querySelector('#discipline-action [role="alert"]')?.textContent).toContain('Não foi possível cadastrar');
    expect(page.querySelector<HTMLInputElement>('input[formControlName="name"]')!.value).toBe('Ana');
  });
});
