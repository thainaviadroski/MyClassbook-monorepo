import { DatePipe } from '@angular/common';
import { Component, LOCALE_ID, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterOutlet } from '@angular/router';
import {
  LucideChevronLeft,
  LucideChevronRight,
  LucideEye,
  LucidePencil,
  LucidePlus,
  LucideRotateCw,
  LucideSearch,
} from '@lucide/angular';

import { Skeleton } from '../../components/skeleton/skeleton';
import { CourseWithDisciplines } from '../../shared/models';
import { CoursesStore } from './courses.store';

type CourseSort = 'nameAsc' | 'nameDesc' | 'university' | 'newest' | 'oldest' | 'disciplines';
type DisciplineFilter = 'all' | 'with' | 'without';

@Component({
  selector: 'app-courses',
  imports: [
    RouterLink,
    RouterOutlet,
    DatePipe,
    FormsModule,
    Skeleton,
    LucideChevronLeft,
    LucideChevronRight,
    LucideEye,
    LucidePencil,
    LucidePlus,
    LucideRotateCw,
    LucideSearch,
  ],
  providers: [CoursesStore],
  templateUrl: './courses.html',
})
export class Courses {
  protected readonly store = inject(CoursesStore);
  private readonly collator = new Intl.Collator(inject(LOCALE_ID), { sensitivity: 'base' });

  protected readonly search = signal('');
  protected readonly disciplineFilter = signal<DisciplineFilter>('all');
  protected readonly sort = signal<CourseSort>('nameAsc');
  protected readonly pageSize = signal(10);
  protected readonly pageSizes = [10, 25, 50];

  protected readonly universities = computed(() =>
    [...new Set(this.store.courses().map((course) => course.university).filter(Boolean))].sort(
      this.collator.compare,
    ),
  );
  protected readonly university = linkedSignal<string[], string>({
    source: this.universities,
    computation: (universities, previous) => {
      const selected = previous?.value ?? '';
      return universities.includes(selected) ? selected : '';
    },
  });

  private readonly comparisons: Record<
    CourseSort,
    (a: CourseWithDisciplines, b: CourseWithDisciplines) => number
  > = {
    nameAsc: (a, b) => this.collator.compare(a.course, b.course),
    nameDesc: (a, b) => this.collator.compare(b.course, a.course),
    university: (a, b) => this.collator.compare(a.university, b.university),
    newest: (a, b) => Date.parse(b.created) - Date.parse(a.created),
    oldest: (a, b) => Date.parse(a.created) - Date.parse(b.created),
    disciplines: (a, b) => b.disciplines.length - a.disciplines.length,
  };

  protected readonly matchingCourses = computed(() => {
    const search = this.normalizeSearch(this.search().trim());
    const university = this.university();
    const disciplineFilter = this.disciplineFilter();
    const compare = this.comparisons[this.sort()];

    return this.store.courses()
      .filter((course) => !university || course.university === university)
      .filter(
        (course) =>
          disciplineFilter === 'all' || (course.disciplines.length > 0) === (disciplineFilter === 'with'),
      )
      .filter(
        (course) =>
          !search ||
          this.normalizeSearch(course.course).includes(search) ||
          this.normalizeSearch(course.university).includes(search),
      )
      .sort((a, b) => compare(a, b) || this.comparisons.nameAsc(a, b) || a.id - b.id);
  });

  protected readonly pageCount = computed(() =>
    Math.max(1, Math.ceil(this.matchingCourses().length / this.pageSize())),
  );
  protected readonly page = linkedSignal<number, number>({
    source: this.pageCount,
    computation: (pageCount, previous) => Math.min(previous?.value ?? 1, pageCount),
  });
  protected readonly firstRow = computed(() => (this.page() - 1) * this.pageSize());
  protected readonly pageCourses = computed(() =>
    this.matchingCourses().slice(this.firstRow(), this.firstRow() + this.pageSize()),
  );

  /** Placeholder rows shown on the first load. Varied widths look more like real data. */
  protected readonly skeletonRows = [
    { course: 'w-40', university: 'w-48' },
    { course: 'w-32', university: 'w-36' },
    { course: 'w-44', university: 'w-52' },
    { course: 'w-28', university: 'w-40' },
    { course: 'w-36', university: 'w-44' },
  ];

  constructor() {
    this.store.load();
  }

  protected clearFilters(): void {
    this.search.set('');
    this.university.set('');
    this.disciplineFilter.set('all');
    this.page.set(1);
  }

  private normalizeSearch(value: string): string {
    return value.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();
  }
}
