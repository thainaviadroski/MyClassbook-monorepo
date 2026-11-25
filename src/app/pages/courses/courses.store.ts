import { Injectable, inject, signal } from '@angular/core';

import { CourseService } from '../../services';
import { CourseWithDisciplines } from '../../shared/models';

/**
 * State for the Courses page. Provided by the `Courses` component, so the
 * modal rendered in its child <router-outlet> shares the same instance and
 * can ask the list to reload after a save.
 */
@Injectable()
export class CoursesStore {
  private readonly courseService = inject(CourseService);

  readonly courses = signal<CourseWithDisciplines[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.courseService.findAll().subscribe({
      next: (courses) => {
        this.courses.set(courses);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Não foi possível carregar os cursos. Tente novamente mais tarde.');
        this.loading.set(false);
      },
    });
  }
}
