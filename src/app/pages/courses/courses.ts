import { DatePipe } from '@angular/common';
import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';

import { CoursesStore } from './courses.store';

@Component({
  selector: 'app-courses',
  imports: [RouterLink, RouterOutlet, DatePipe],
  providers: [CoursesStore],
  templateUrl: './courses.html',
})
export class Courses {
  protected readonly store = inject(CoursesStore);

  constructor() {
    this.store.load();
  }
}
