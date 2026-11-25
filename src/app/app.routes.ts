import { Routes } from '@angular/router';


export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/home/home').then(m => m.Home)
  },
  {
    // Componentless parent: the list and the detail page are siblings, so the
    // detail page is not rendered inside the list's <router-outlet>.
    path: 'courses',
    data: { breadcrumb: 'Cursos' },
    children: [
      {
        path: '',
        loadComponent: () => import('./pages/courses/courses').then(m => m.Courses),
        // The modal is a child route: the URL holds its state, so a refresh reopens it.
        children: [
          {
            path: 'new',
            data: { breadcrumb: 'Novo curso' },
            loadComponent: () =>
              import('./pages/courses/course-form-modal/course-form-modal').then(m => m.CourseFormModal)
          },
          {
            path: ':id/edit',
            data: { breadcrumb: 'Editar curso' },
            loadComponent: () =>
              import('./pages/courses/course-form-modal/course-form-modal').then(m => m.CourseFormModal)
          }
        ]
      },
      {
        path: ':id',
        data: { breadcrumb: 'Detalhes' },
        loadComponent: () =>
          import('./pages/courses/course-detail/course-detail').then(m => m.CourseDetail),
        children: [
          {
            path: 'disciplines/new',
            data: { breadcrumb: 'Nova disciplina' },
            loadComponent: () =>
              import('./pages/courses/course-detail/discipline-form-modal/discipline-form-modal').then(
                m => m.DisciplineFormModal
              )
          },
          {
            path: 'disciplines/:disciplineId/edit',
            data: { breadcrumb: 'Editar disciplina' },
            loadComponent: () =>
              import('./pages/courses/course-detail/discipline-form-modal/discipline-form-modal').then(
                m => m.DisciplineFormModal
              )
          }
        ]
      }
    ]
  },
  {
    path: 'disciplines',
    data: { breadcrumb: 'Disciplinas' },
    children: [
      {
        path: '',
        loadComponent: () => import('./pages/disciplines/disciplines').then(m => m.Disciplines)
      },
      {
        path: ':id',
        data: { breadcrumb: 'Detalhes' },
        loadComponent: () =>
          import('./pages/disciplines/discipline-detail/discipline-detail').then(m => m.DisciplineDetail)
      }
    ]
  }
];
