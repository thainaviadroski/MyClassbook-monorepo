import { Component, computed, inject, input } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRouteSnapshot, NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter, map, startWith } from 'rxjs';

export interface BreadcrumbItem {
  label: string;
  /** Router link. Omit for the current (last) page. */
  url?: string;
}

/**
 * Value for `data.breadcrumb` on a route: a fixed label, or a function
 * that builds it from the route (e.g. from a resolved entity or a param).
 */
export type BreadcrumbData = string | ((route: ActivatedRouteSnapshot) => string);

@Component({
  selector: 'app-breadcrumbs',
  imports: [RouterLink],
  templateUrl: './breadcrumbs.html',
})
export class Breadcrumbs {
  private readonly router = inject(Router);

  /** Explicit trail. When set, it replaces the trail built from the router. */
  readonly items = input<BreadcrumbItem[] | null>(null);

  /** Show the leading "Home" link. */
  readonly showHome = input<boolean>(true);

  readonly homeLabel = input<string>('Início');

  /** Hide the component when the only crumb would be Home. */
  readonly hideOnRoot = input<boolean>(true);

  private readonly routeItems = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      startWith(null),
      map(() => this.buildFromRoute(this.router.routerState.snapshot.root)),
    ),
    { initialValue: [] as BreadcrumbItem[] },
  );

  protected readonly crumbs = computed<BreadcrumbItem[]>(() => {
    const trail = this.items() ?? this.routeItems();
    const all = this.showHome() ? [{ label: this.homeLabel(), url: '/' }, ...trail] : [...trail];

    // The last crumb is the current page: never a link.
    if (all.length) {
      const last = all[all.length - 1];
      all[all.length - 1] = { label: last.label };
    }
    return all;
  });

  protected readonly visible = computed(() => {
    const count = this.crumbs().length;
    if (count === 0) return false;
    return !(this.hideOnRoot() && this.showHome() && count === 1);
  });

  private buildFromRoute(root: ActivatedRouteSnapshot): BreadcrumbItem[] {
    const items: BreadcrumbItem[] = [];
    const segments: string[] = [];
    let route: ActivatedRouteSnapshot | null = root;

    while (route) {
      segments.push(...route.url.map((s) => s.path));

      // Only routes that declare a breadcrumb themselves (not inherited from a parent).
      const data = route.routeConfig?.data?.['breadcrumb'] as BreadcrumbData | undefined;
      if (data) {
        const label = typeof data === 'function' ? data(route) : data;
        const url = '/' + segments.join('/');
        // Skip duplicates (e.g. an empty-path child that repeats its parent's url).
        if (label && items.at(-1)?.url !== url) items.push({ label, url });
      }

      route = route.firstChild;
    }
    return items;
  }
}
