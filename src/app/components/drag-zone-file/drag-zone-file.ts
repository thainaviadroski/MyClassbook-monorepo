import { DecimalPipe } from '@angular/common';
import { Component, LOCALE_ID, computed, inject, input, output, signal } from '@angular/core';

export interface RejectedFile {
  file: File;
  reason: 'type' | 'size';
  message: string;
}

@Component({
  selector: 'app-drag-zone-file',
  imports: [DecimalPipe],
  templateUrl: './drag-zone-file.html',
  styleUrl: './drag-zone-file.css',
})
export class DragZoneFile {
  private readonly locale = inject(LOCALE_ID);
  private readonly sizeFormatter = new Intl.NumberFormat(this.locale, {
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  });

  /**
   * Accepted types. Supports extensions ('.pdf'), MIME types ('application/pdf')
   * and wildcards ('image/*'). Empty array accepts everything.
   */
  readonly acceptedTypes = input<string[]>([]);

  /** Maximum size per file, in megabytes. 0 or less disables the limit. */
  readonly maxSize = input<number>(5);

  /** Allow selecting more than one file. */
  readonly multiple = input<boolean>(false);

  readonly disabled = input<boolean>(false);

  /** Emits the current list of valid files whenever it changes. */
  readonly filesChange = output<File[]>();

  /** Emits the files that failed validation on the last selection. */
  readonly rejected = output<RejectedFile[]>();

  protected readonly files = signal<File[]>([]);
  protected readonly errors = signal<RejectedFile[]>([]);
  protected readonly isDragging = signal(false);

  /** Value for the native input's `accept` attribute. */
  protected readonly acceptAttr = computed(() => this.acceptedTypes().join(','));

  protected readonly acceptLabel = computed(() => {
    const types = this.acceptedTypes();
    return types.length ? types.map((t) => t.replace(/^\./, '').toUpperCase()).join(', ') : 'Qualquer tipo';
  });

  protected readonly zoneClasses = computed(() => {
    if (this.disabled()) {
      return 'cursor-not-allowed opacity-60 border-slate-300 dark:border-slate-700';
    }
    if (this.isDragging()) {
      return 'cursor-pointer border-brand-500 bg-brand-50 dark:bg-brand-950';
    }
    return 'cursor-pointer border-slate-300 hover:border-brand-400 dark:border-slate-700';
  });

  private dragCounter = 0;

  protected onDragEnter(event: DragEvent): void {
    event.preventDefault();
    if (this.disabled()) return;
    this.dragCounter++;
    this.isDragging.set(true);
  }

  protected onDragOver(event: DragEvent): void {
    event.preventDefault();
    if (event.dataTransfer) {
      event.dataTransfer.dropEffect = this.disabled() ? 'none' : 'copy';
    }
  }

  protected onDragLeave(event: DragEvent): void {
    event.preventDefault();
    if (this.disabled()) return;
    this.dragCounter = Math.max(0, this.dragCounter - 1);
    if (this.dragCounter === 0) this.isDragging.set(false);
  }

  protected onDrop(event: DragEvent): void {
    event.preventDefault();
    this.dragCounter = 0;
    this.isDragging.set(false);
    if (this.disabled()) return;
    const list = event.dataTransfer?.files;
    if (list?.length) this.handleFiles(Array.from(list));
  }

  protected onInputChange(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    if (inputEl.files?.length) this.handleFiles(Array.from(inputEl.files));
    // Reset so selecting the same file again still fires `change`.
    inputEl.value = '';
  }

  protected removeFile(index: number): void {
    this.files.update((list) => list.filter((_, i) => i !== index));
    this.filesChange.emit(this.files());
  }

  /** Clears the selected files and errors. */
  clear(): void {
    this.files.set([]);
    this.errors.set([]);
    this.filesChange.emit([]);
  }

  protected formatSize(bytes: number): string {
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${this.sizeFormatter.format(bytes / 1024)} KB`;
    return `${this.sizeFormatter.format(bytes / (1024 * 1024))} MB`;
  }

  private handleFiles(incoming: File[]): void {
    const candidates = this.multiple() ? incoming : incoming.slice(0, 1);
    const valid: File[] = [];
    const rejected: RejectedFile[] = [];

    for (const file of candidates) {
      const error = this.validate(file);
      if (error) rejected.push(error);
      else valid.push(file);
    }

    if (!this.multiple() && incoming.length > 1) {
      rejected.push({
        file: incoming[1],
        reason: 'type',
        message: 'Apenas um arquivo é permitido.',
      });
    }

    this.errors.set(rejected);
    if (rejected.length) this.rejected.emit(rejected);

    if (valid.length) {
      if (this.multiple()) {
        // Avoid duplicates (same name + size + lastModified).
        const key = (f: File) => `${f.name}|${f.size}|${f.lastModified}`;
        const existing = new Set(this.files().map(key));
        this.files.update((list) => [...list, ...valid.filter((f) => !existing.has(key(f)))]);
      } else {
        this.files.set([valid[0]]);
      }
      this.filesChange.emit(this.files());
    }
  }

  private validate(file: File): RejectedFile | null {
    if (!this.isTypeAccepted(file)) {
      return {
        file,
        reason: 'type',
        message: `"${file.name}" não é um tipo permitido (${this.acceptLabel()}).`,
      };
    }

    const maxMb = this.maxSize();
    if (maxMb > 0 && file.size > maxMb * 1024 * 1024) {
      return {
        file,
        reason: 'size',
        message: `"${file.name}" excede o tamanho máximo de ${maxMb.toLocaleString(this.locale)} MB.`,
      };
    }

    return null;
  }

  private isTypeAccepted(file: File): boolean {
    const types = this.acceptedTypes();
    if (!types.length) return true;

    const name = file.name.toLowerCase();
    const mime = (file.type || '').toLowerCase();

    return types.some((raw) => {
      const type = raw.trim().toLowerCase();
      if (!type) return false;
      if (type.startsWith('.')) return name.endsWith(type);
      if (type.endsWith('/*')) return mime.startsWith(type.slice(0, -1));
      return mime === type;
    });
  }
}
