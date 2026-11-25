import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { ThemeService } from '../../shared/theme/theme.service';

interface NavLink {
  path: string;
  label: string;
}

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './navbar.html',
})
export class Navbar {
  protected readonly themeService = inject(ThemeService);
  protected readonly menuOpen = signal(false);

  protected readonly links: NavLink[] = [
    { path: '/dashboard', label: 'Painel' },
    { path: '/courses', label: 'Cursos' },
    { path: '/disciplines', label: 'Disciplinas' },
    { path: '/students', label: 'Alunos' },
    { path: '/notes', label: 'Notas' },
  ];

  protected toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }

  protected closeMenu(): void {
    this.menuOpen.set(false);
  }
}
