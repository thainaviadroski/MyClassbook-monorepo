import { DatePipe, DecimalPipe } from '@angular/common';
import {
  Component,
  ElementRef,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { Subscription, forkJoin, map } from 'rxjs';

import { Skeleton } from '../../../components/skeleton/skeleton';
import { CourseService, DisciplineService } from '../../../services';
import { Course, Discipline } from '../../../shared/models';

/**
 * `/courses/:id`: course details and the list of its disciplines.
 * The "New discipline" modal is the child route `disciplines/new`, rendered in
 * this page's <router-outlet>. It injects this component to read the course
 * and to reload the list after a save.
 */
@Component({
  selector: 'app-course-detail',
  imports: [RouterLink, RouterOutlet, DatePipe, DecimalPipe, Skeleton],
  templateUrl: './course-detail.html',
})
export class CourseDetail {
  private readonly courseService = inject(CourseService);
  private readonly disciplineService = inject(DisciplineService);

  /** Route param `:id` (bound via withComponentInputBinding). */
  readonly id = input.required<string>();

  readonly course = signal<Course | null>(null);
  protected readonly disciplines = signal<Discipline[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly skeletonRows = ['w-48', 'w-36', 'w-56'];

  private loadSub?: Subscription;

  constructor() {
    // (Re)load whenever the id changes, e.g. /courses/1 -> /courses/2.
    effect((onCleanup) => {
      this.load(Number(this.id()));
      onCleanup(() => this.loadSub?.unsubscribe());
    });
  }

  /** Loads the course and its disciplines together. */
  protected load(id: number): void {
    this.loadSub?.unsubscribe();
    this.course.set(null);
    this.disciplines.set([]);
    this.loading.set(true);
    this.error.set(null);

    this.loadSub = forkJoin({
      course: this.courseService.findById(id),
      disciplines: this.findDisciplines(id),
    }).subscribe({
      next: ({ course, disciplines }) => {
        this.course.set(course);
        this.disciplines.set(disciplines);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Não foi possível carregar o curso. Verifique se ele existe e tente novamente.');
        this.loading.set(false);
      },
    });
  }

  protected retry(): void {
    this.load(Number(this.id()));
  }

  /** Reloads only the discipline list. Called by the modal after a save. */
  reloadDisciplines(): void {
    this.findDisciplines(Number(this.id())).subscribe({
      next: (disciplines) => this.disciplines.set(disciplines),
      error: () => this.error.set('Não foi possível recarregar as disciplinas. Tente novamente mais tarde.'),
    });
  }

  // --- Delete -------------------------------------------------------------

  private readonly deleteDialog = viewChild.required<ElementRef<HTMLDialogElement>>('deleteDialog');

  /** Discipline waiting for delete confirmation. */
  protected readonly toDelete = signal<Discipline | null>(null);
  protected readonly deleting = signal(false);
  protected readonly deleteError = signal<string | null>(null);

  protected askDelete(discipline: Discipline): void {
    this.toDelete.set(discipline);
    this.deleteError.set(null);
    this.deleteDialog().nativeElement.showModal();
  }

  protected cancelDelete(): void {
    if (this.deleting()) return;
    this.deleteDialog().nativeElement.close();
    this.toDelete.set(null);
  }

  protected confirmDelete(): void {
    const discipline = this.toDelete();
    if (!discipline || this.deleting()) return;

    this.deleting.set(true);
    this.deleteError.set(null);
    this.disciplineService.delete(discipline.id).subscribe({
      next: () => {
        this.deleting.set(false);
        this.disciplines.update((list) => list.filter((d) => d.id !== discipline.id));
        this.cancelDelete();
      },
      error: () => {
        this.deleting.set(false);
        // e.g. the backend refuses because the discipline still has grades.
        this.deleteError.set('Não foi possível excluir a disciplina. Ela pode ter notas registradas.');
      },
    });
  }

  /** ESC key on the confirm dialog. */
  protected onDeleteCancel(event: Event): void {
    event.preventDefault();
    this.cancelDelete();
  }

  /** The API has no `?courseId=` filter, so filter the full list on the client. */
  private findDisciplines(courseId: number) {
    return this.disciplineService
      .findAll()
      .pipe(
        map((all) =>
          all
            .filter((d) => d.courseId === courseId)
            .sort((a, b) => a.discipline.localeCompare(b.discipline)),
        ),
      );
  }
}
