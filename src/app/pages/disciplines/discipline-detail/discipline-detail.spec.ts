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

  const discipline = {
    id: 7,
    discipline: 'Cálculo',
    course: 'Matemática',
    courseId: 3,
    codClass: 'T1',
    academicTerm: '2026/2',
    finalGrade: 0,
  };
  const ana = { id: 11, name: 'Ana', ra: '001' };
  const bruno = { id: 12, name: 'Bruno', ra: '002' };
  const carla = { id: 13, name: 'Carla', ra: '003' };
  const studentsUrl = '/api/students';
  const gradesUrl = '/api/grades?disciplineId=7';

  function grade(id: number, value: number, description: string, studentId = 11, studentName = 'Ana') {
    return {
      id,
      studentId,
      studentName,
      disciplineId: 7,
      grade: value,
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
      (candidate) => candidate.textContent?.trim() === label,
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

  function selectStudent(index: number): void {
    const select = page.querySelector('select')!;
    select.selectedIndex = index;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function flushGradebook(students: unknown[] = [ana], grades: unknown[] = []): void {
    http.expectOne(studentsUrl).flush(students);
    http.expectOne(gradesUrl).flush(grades);
    fixture.detectChanges();
  }

  function load(finalGrade: number | null = 0, students: unknown[] = [ana], grades: unknown[] = []): void {
    http.expectOne('/api/disciplines/7').flush({ ...discipline, finalGrade });
    flushGradebook(students, grades);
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
    expect(page.querySelector('dl')?.textContent).toContain('0.00');
    const previousStudents = http.expectOne(studentsUrl);
    const previousGrades = http.expectOne(gradesUrl);

    fixture.componentRef.setInput('id', '8');
    fixture.detectChanges();
    expect(previousStudents.cancelled).toBeTrue();
    expect(previousGrades.cancelled).toBeTrue();
    expect(page.querySelector('h1')).toBeNull();
    http.expectOne('/api/disciplines/8').flush({ ...discipline, id: 8, discipline: 'Álgebra' });
    http.expectOne(studentsUrl).flush([]);
    http.expectOne('/api/grades?disciplineId=8').flush([]);
    fixture.detectChanges();
    expect(page.querySelector('h1')?.textContent).toBe('Álgebra');
    expect(page.textContent).toContain('Nenhum estudante cadastrado');
  });

  it('lists every student with one column per assessment and the running total', () => {
    load(10, [carla, bruno, ana], [
      grade(1, 3, 'Prova 1'),
      grade(2, 2.5, 'Trabalho'),
      grade(3, 4, 'prova 1 ', 12, 'Bruno'),
    ]);

    const headers = Array.from(page.querySelectorAll('thead th')).map((th) => th.textContent?.trim());
    expect(headers).toEqual(['Estudante', 'Prova 1', 'Trabalho', 'Total', 'Ações']);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '3.00', '2.50', '5.50 / 10.00', '+ Nota'],
      ['Bruno RA 002', '4.00', '—', '4.00 / 10.00', '+ Nota'],
      ['Carla RA 003', '—', '—', '0.00 / 10.00', '+ Nota'],
    ]);
  });

  it('shows students without grades before any grade exists', () => {
    load(10, [ana, bruno]);
    expect(rowTexts()).toEqual([
      ['Ana RA 001', '0.00 / 10.00', '+ Nota'],
      ['Bruno RA 002', '0.00 / 10.00', '+ Nota'],
    ]);
  });

  it('offers a retry when students or grades fail to load', () => {
    http.expectOne('/api/disciplines/7').flush(discipline);
    const failedGrades = http.expectOne(gradesUrl);
    http.expectOne(studentsUrl).flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();
    expect(failedGrades.cancelled).toBeTrue();
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Não foi possível carregar os estudantes e as notas');

    clickButton('Tentar novamente');
    flushGradebook([ana]);
    expect(rowTexts()[0][0]).toBe('Ana RA 001');
  });

  it('saves a zero grade with its description and refreshes the gradebook', () => {
    load();
    clickButton('Adicionar nota');

    selectStudent(1);
    type('input[formControlName="description"]', '  Prova 1 ');
    type('input[type="number"]', '0');
    expect(findButton('Salvar nota')!.disabled).toBeFalse();
    clickButton('Salvar nota');

    const create = http.expectOne({ method: 'POST', url: '/api/grades' });
    expect(create.request.body).toEqual({ disciplineId: 7, studentId: 11, grade: 0, description: 'Prova 1' });
    const saved = grade(20, 0, 'Prova 1');
    create.flush(saved);
    flushGradebook([ana], [saved]);
    expect(rowTexts()).toEqual([['Ana RA 001', '0.00', '0.00 / 10.00', '+ Nota']]);
  });

  it('requires a description for every grade', () => {
    load();
    clickButton('Adicionar nota');

    selectStudent(1);
    type('input[type="number"]', '5');
    expect(findButton('Salvar nota')!.disabled).toBeTrue();
  });

  it('blocks a grade that would push the total past the discipline final grade', () => {
    load(10, [ana], [grade(1, 7, 'Prova 1')]);
    clickButton('+ Nota');

    expect(page.querySelector('select')!.selectedIndex).toBe(1);
    expect(page.querySelector('#discipline-action')?.textContent).toContain('Disponível para este estudante: 3.00');

    type('input[formControlName="description"]', 'Trabalho');
    type('input[type="number"]', '3.5');
    expect(page.querySelector('#discipline-action')?.textContent).toContain('ultrapassa a nota final');
    expect(findButton('Salvar nota')!.disabled).toBeTrue();

    type('input[type="number"]', '3');
    expect(findButton('Salvar nota')!.disabled).toBeFalse();
  });

  it('blocks repeating an assessment the student already has', () => {
    load(10, [ana], [grade(1, 2, 'Prova 1')]);
    clickButton('+ Nota');

    type('input[formControlName="description"]', 'PROVA 1');
    type('input[type="number"]', '1');
    expect(page.querySelector('#discipline-action')?.textContent).toContain('já possui a nota');
    expect(findButton('Salvar nota')!.disabled).toBeTrue();
  });

  it('imports a CSV for the current discipline and reloads the gradebook', () => {
    load(0, []);
    clickButton('Adicionar estudantes');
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

  it('registers students manually and shows them in the gradebook', () => {
    load(0, []);
    clickButton('Adicionar estudantes');
    clickButton('Cadastro manual');

    type('input[formControlName="name"]', ' Ana ');
    type('input[formControlName="ra"]', '001');
    clickButton('Cadastrar estudante');

    const create = http.expectOne({ method: 'POST', url: '/api/students' });
    expect(create.request.body).toEqual({ name: 'Ana', ra: '001' });
    create.flush(ana);
    flushGradebook([ana]);

    expect(page.querySelector('#discipline-action')?.textContent).toContain('1 estudante(s) cadastrado(s)');
    expect(page.querySelector<HTMLInputElement>('input[formControlName="name"]')!.value).toBe('');
    expect(findButton('Cadastrar estudante')!.disabled).toBeTrue();
    expect(rowTexts()).toEqual([['Ana RA 001', '0.00 / 10.00', '+ Nota']]);

    clickButton('Lançar nota');
    expect(page.querySelector('select')!.selectedIndex).toBe(1);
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
