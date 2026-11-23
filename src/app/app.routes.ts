import { Routes } from '@angular/router';


export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/home/home').then(m => m.Home)
  },
  {
    path: 'courses',
    data: { breadcrumb: 'Courses' },
    loadComponent: () => import('./pages/courses/courses').then(m => m.Courses),
    // The modal is a child route: the URL holds its state, so a refresh reopens it.
    children: [
      {
        path: 'new',
        data: { breadcrumb: 'New course' },
        loadComponent: () =>
          import('./pages/courses/course-form-modal/course-form-modal').then(m => m.CourseFormModal)
      },
      {
        path: ':id/edit',
        data: { breadcrumb: 'Edit course' },
        loadComponent: () =>
          import('./pages/courses/course-form-modal/course-form-modal').then(m => m.CourseFormModal)
      }
    ]
  },
  {
    path: 'disciplines',
    data: { breadcrumb: 'Disciplines' },
    loadComponent: () => import('./pages/disciplines/disciplines').then(m => m.Disciplines)
  }
];
