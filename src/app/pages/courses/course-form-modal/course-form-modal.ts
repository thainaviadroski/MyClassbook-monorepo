import {
  Component,
  ElementRef,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { Observable } from 'rxjs';

import { CourseService } from '../../../services';
import { Course } from '../../../shared/models';
import { CoursesStore } from '../courses.store';

/**
 * Create/edit modal for a course. It is rendered by the child routes
 * `/courses/new` and `/courses/:id/edit`, so the URL is the source of truth:
 * reloading the page reopens the modal, and closing it navigates back to `/courses`.
 */
@Component({
  selector: 'app-course-form-modal',
  imports: [ReactiveFormsModule],
  templateUrl: './course-form-modal.html',
})
export class CourseFormModal {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly router = inject(Router);
  private readonly courseService = inject(CourseService);
  private readonly store = inject(CoursesStore);

  /** Route param `:id` (bound via withComponentInputBinding). Undefined on `/new`. */
  readonly id = input<string>();

  protected readonly isEdit = computed(() => this.id() !== undefined);
  protected readonly loading = signal(false);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly form = this.fb.group({
    course: ['', [Validators.required, Validators.maxLength(255)]],
    university: ['', [Validators.required, Validators.maxLength(255)]],
    createBy: ['', [Validators.required, Validators.maxLength(255)]],
  });

  constructor() {
    afterNextRender(() => this.dialog().nativeElement.showModal());

    // (Re)load whenever the id changes, e.g. /courses/1/edit -> /courses/2/edit.
    effect((onCleanup) => {
      const id = this.id();
      this.error.set(null);
      this.form.reset();

      const createBy = this.form.controls.createBy;
      if (id === undefined) {
        createBy.enable();
        return;
      }
      // Not part of CourseUpdateRequest: shown read-only when editing.
      createBy.disable();

      this.loading.set(true);
      const sub = this.courseService.findById(Number(id)).subscribe({
        next: (course) => {
          this.form.patchValue(course);
          this.loading.set(false);
        },
        error: () => {
          this.error.set('Course not found.');
          this.loading.set(false);
        },
      });
      onCleanup(() => sub.unsubscribe());
    });
  }

  protected save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }

    const { course, university, createBy } = this.form.getRawValue();
    const id = this.id();
    const request$: Observable<Course> =
      id === undefined
        ? this.courseService.create({ course, university, createBy })
        : this.courseService.update(Number(id), { course, university });

    this.saving.set(true);
    this.error.set(null);
    request$.subscribe({
      next: () => {
        this.saving.set(false);
        this.store.load();
        this.close();
      },
      error: () => {
        this.saving.set(false);
        this.error.set('Could not save the course. Try again.');
      },
    });
  }

  protected close(): void {
    // Navigating to the parent route destroys this component (and the dialog).
    this.router.navigate(['/courses']);
  }

  /** ESC key: let the router own closing, so the URL stays in sync. */
  protected onCancel(event: Event): void {
    event.preventDefault();
    this.close();
  }

  /** Click on the backdrop (the <dialog> itself, outside its content box). */
  protected onDialogClick(event: MouseEvent): void {
    if (event.target === this.dialog().nativeElement) this.close();
  }

  protected showError(name: 'course' | 'university' | 'createBy'): boolean {
    const control = this.form.controls[name];
    return control.invalid && control.touched;
  }
}
