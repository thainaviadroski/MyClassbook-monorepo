import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';

import { DisciplineService } from '../../services';
import { DISCIPLINE_DURATION_LABELS, Discipline } from '../../shared/models';

@Component({
  selector: 'app-disciplines',
  imports: [DatePipe, RouterLink],
  templateUrl: './disciplines.html',
  styleUrl: './disciplines.css',
})
export class Disciplines {
  private readonly disciplineService = inject(DisciplineService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly disciplines = signal<Discipline[]>([]);
  protected readonly loading = signal(false);
  protected readonly loadFailed = signal(false);
  protected readonly durationLabels = DISCIPLINE_DURATION_LABELS;

  constructor() {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.loadFailed.set(false);

    this.disciplineService.findAll().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (disciplines) => {
        this.disciplines.set([...disciplines].sort((a, b) => a.discipline.localeCompare(b.discipline)));
        this.loading.set(false);
      },
      error: () => {
        this.loadFailed.set(true);
        this.loading.set(false);
      },
    });
  }
}
