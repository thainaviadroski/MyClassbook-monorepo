import { Component } from '@angular/core';

/**
 * A pulsing placeholder block shown while content loads.
 * Size and shape come from the classes set by the caller, e.g.
 * `<app-skeleton class="h-4 w-32" />` or `<app-skeleton class="size-10 rounded-full" />`.
 *
 * It is decorative (`aria-hidden`): the surrounding container should set
 * `aria-busy="true"` and provide screen-reader text such as "Loading…".
 */
@Component({
  selector: 'app-skeleton',
  template: '',
  host: {
    'aria-hidden': 'true',
    class: 'block rounded-md bg-slate-200 motion-safe:animate-pulse dark:bg-slate-800',
  },
})
export class Skeleton {}
