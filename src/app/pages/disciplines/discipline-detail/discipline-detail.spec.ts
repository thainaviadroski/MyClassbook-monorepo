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
      ['Ana RA 001', '7.50 Valor: 3.0', '2.50', '2.50', '5.5'],
      ['Bruno RA 002', '10.00 Valor: 4.0', '—', '0.00', '4.0'],
      ['Carla RA 003', '—', '—', '0.00', '0.0'],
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
      ['Ana RA 001', '7.50 Valor: 3.0', '—', '0.00', '3.0'],
      ['Bruno RA 002', '—', '1.00', '1.00', '1.0'],
      ['Carla RA 003', '5.00 Valor: 2.0', '—', '0.00', '2.0'],
    ]);
  });

  it('always shows the exam column, even before any grade exists', () => {
    load([ana, bruno]);
    expect(headers()).toEqual(['Estudante', 'Prova', 'Trabalhos', 'Total']);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '—', '0.00', '0.0'],
      ['Bruno RA 002', '—', '0.00', '0.0'],
    ]);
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
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '0.00 Valor: 0.0', '0.00', '0.0']);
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
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '8.01 Valor: 4.9', '2.00', '2.00', '6.9']);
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
    expect(rowTexts()[0]).toEqual(['Ana RA 001', '—', '5.00', '1.00', '6.00', '6.0']);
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
    expect(rowTexts()[0].at(-1)).toBe('6.0');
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
    expect(rowTexts()).toEqual([['Ana RA 001', '—', '0.00', '0.0']]);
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
