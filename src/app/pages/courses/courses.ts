import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

import { Skeleton } from '../../components/skeleton/skeleton';
import { CoursesStore } from './courses.store';

@Component({
  selector: 'app-courses',
  imports: [RouterLink, RouterOutlet, DatePipe, Skeleton],
  providers: [CoursesStore],
  templateUrl: './courses.html',
})
export class Courses {
  protected readonly store = inject(CoursesStore);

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
}
