# MyClassBook front-end implementation plan

This plan is based on the OpenAPI spec at `http://localhost:8080/v3/api-docs` (OpenAPI 3.1, fetched 2026-11-02) and the Angular 21 project in this repo.

## 0. What changed since the last plan

- **Notes were renamed to Grades.** The endpoint is now `/api/v1/grades` and the schemas are `Grades*`. Everything called "note" in the code and UI becomes "grade".
- **New resource: Courses** (`/api/v1/courses`), with `course`, `university` and `createBy`.
- **Disciplines now belong to a course.** `course` (free text) was replaced by `courseId` (required on create). The response returns both `courseId` and `course` (the course name).
- **PATCH bodies reject empty strings.** Update requests have `minLength: 1` on every text field. Create requests have `minLength: 0`, but the fields are still required.

## 1. What the API gives us

| Resource | Endpoints | Fields |
|---|---|---|
| **Courses** | `GET/POST /api/v1/courses`, `GET/PATCH/DELETE /api/v1/courses/{id}` | create: `course` (≤255), `university` (≤255), `createBy` (≤255), all required. Update allows only `course` and `university`. Response also has `updated` (date-time) |
| **Disciplines** | `GET/POST /api/v1/disciplines`, `GET/PATCH/DELETE /api/v1/disciplines/{id}` | create: `discipline` (≤255), `courseId`, `codClass` (≤10), all required. Update allows all three. Response also has `course` (the course name) |
| **Students** | `GET/POST /api/v1/students`, `GET/PATCH/DELETE /api/v1/students/{id}`, `POST /api/v1/students/import?disciplineId=` (multipart `file`, CSV) | `name` (≤255), `ra` (≤20), both required. Import returns the imported students |
| **Grades** | `GET /api/v1/grades?studentId=&disciplineId=` (both optional), `POST`, `GET/PATCH/DELETE /api/v1/grades/{id}` | create: `studentId`, `disciplineId`, `grade` (0–10) required, `description` (≤100) optional. Update allows only `grade` and `description`. Response also has `studentName` and `discipline` |

Every response includes `id` and `created` (date-time). The API has no auth, no pagination and no error schema. All updates are PATCH, so they can be partial. Every response is declared as `*/*`, so the client should send `Accept: application/json`.

The data now forms a hierarchy: **Course → Disciplines → (Students via CSV import) → Grades**.

### Gaps and questions for the backend

1. **Students still aren't linked to disciplines.** The CSV import takes a `disciplineId`, but `StudentsResponse` has no discipline field, and no endpoint lists the students in a discipline. Workaround: show a discipline's class through its grades (`GET /grades?disciplineId=`). Students imported without grades won't appear there. Better fix: add `GET /disciplines/{id}/students`.
2. **No filters for disciplines by course.** `GET /disciplines` has no `courseId` parameter, so the client filters the full list itself. That's fine for small data. Ask for `?courseId=` if the list grows.
3. **`createBy` is a free-text field with no auth.** Who fills it in? For now, the course form asks for it (or keeps the last value in `localStorage`). Once there's auth, the backend should set it.
4. **The CSV format isn't documented.** We need the column layout (for example `name,ra`), whether it has a header row, and which separator it uses.
5. **There's no error contract.** We need to know what a 400 validation error, a 404 and a 409 duplicate `ra` look like before we can show useful messages.
6. **Delete cascade is unknown.** What happens when you delete a course that has disciplines, or a discipline or student that has grades: a cascade, a 409, or orphaned rows?
7. **CORS.** For development, use an Angular dev proxy. Production needs a CORS or reverse-proxy decision.

## 2. Current state of the repo

- Angular 21 standalone app with **Tailwind CSS 4** (`@tailwindcss/postcss`, `.postcssrc.json`). There's no Angular Material.
- `app.config.ts` has only `provideRouter`. There's no `provideHttpClient` yet, and `app.routes.ts` is empty.
- `src/app/layout/navbar` and `layout/footer` are used by `app.ts`. **`src/app/components/layout/{navbar,footer}` is an unused duplicate and should be deleted.**
- `src/app/pages/home` exists but isn't routed.
- `src/app/core/theme/theme.service.ts` exists (light/dark theme).
- `src/app/shared/models/` has `discipline`, `student` and `note` models. **These are out of date**: `note.model.ts` must become `grade.model.ts`, `Discipline` needs `courseId`, and a `course.model.ts` is missing.

## 3. Tech decisions

- **Angular 21 with standalone components, signals and the new control flow** (`@if`, `@for`).
- **HttpClient**: `provideHttpClient(withFetch(), withInterceptors([errorInterceptor]))`.
- **UI**: keep Tailwind, which is already set up. Add `@angular/cdk` for dialogs (`Dialog`), overlays and focus trapping, and build small in-house components (table, form field, toast, confirm dialog) styled with Tailwind. Don't add Angular Material on top of Tailwind.
- **API base URL** goes in `src/environments/` as `apiUrl: '/api/v1'`. Add `proxy.conf.json` pointing `/api` to `http://localhost:8080`, and reference it from `angular.json` under `serve.options.proxyConfig`.
- **Models**: keep them hand-written in `shared/models/` (only 12 small schemas), and update them to match the spec. Optionally add `openapi-typescript` with an `npm run gen:api` script to catch drift like this rename in the future.

## 4. Folder structure

```
src/app/
  core/
    api/courses.service.ts
    api/disciplines.service.ts
    api/students.service.ts    # incl. importCsv(disciplineId, file)
    api/grades.service.ts      # list({studentId?, disciplineId?})
    http/error.interceptor.ts  # map errors → toast
    theme/theme.service.ts     # existing
  shared/
    models/                    # Course, Discipline, Student, Grade + Create/Update DTOs (barrel: index.ts)
    ui/                        # confirm-dialog, toast, page-header, data-table, form-field
    grade.pipe.ts              # 0–10 formatting, color by pass/fail
  layout/                      # existing navbar + footer (delete components/layout duplicate)
  pages/
    home/                      # existing → dashboard
    courses/      list/  form-dialog/  detail/
    disciplines/  list/  form-dialog/  detail/
    students/     list/  form-dialog/  import-dialog/  detail/
    grades/       list/  form-dialog/
  app.routes.ts                # lazy loadComponent per page
```

The repo already uses `pages/` rather than `features/`, so this plan keeps that name.

## 5. Routes and screens

| Route | Screen |
|---|---|
| `/` | Home/dashboard: totals for courses, disciplines, students and grades. Average grade per discipline, worked out on the client from `GET /grades` |
| `/courses` | Table (course, university, created by, created, updated) with search, create/edit dialog and delete with confirmation. Edit allows only course and university |
| `/courses/:id` | Course details and its disciplines (client-side filter of `GET /disciplines` by `courseId`), with an "Add discipline" button that pre-selects the course |
| `/disciplines` | Table (discipline, course, codClass, created) with search and a course filter, plus create/edit dialog (course picked from a select fed by `GET /courses`) and delete with confirmation |
| `/disciplines/:id` | Discipline details (with a link to its course) and its grades in a gradebook table (student, grade, description), with "Add grade" and "Import students (CSV)" buttons |
| `/students` | Table (name, RA, created) with search, create/edit/delete, and an **Import CSV** dialog (choose discipline, then file, then a table of the imported students) |
| `/students/:id` | Student details and their grades across all disciplines, with the average |
| `/grades` | All grades, filtered by student and/or discipline through query params that map to the API filters. Create (pick student, discipline, grade, description) and edit (grade and description only) |

Navbar links: Home, Courses, Disciplines, Students, Grades.

## 6. Implementation phases

1. **Cleanup and foundation**: delete `components/layout`, update the models to the new spec (rename note → grade, add course, add `courseId`), add the environments, the proxy config, `provideHttpClient`, `@angular/cdk`, and lazy routes with the existing home page.
2. **API layer**: the 4 services (typed `Observable`s, `HttpParams` for the grade filters, `FormData` for the CSV import) and the error interceptor. Add unit tests with `HttpTestingController`.
3. **Shared UI**: confirm dialog, toast, data table and form field with Tailwind.
4. **Courses CRUD**: build it first because it has no dependencies. It sets the pattern for the list, form dialog and confirm-delete screens.
5. **Disciplines CRUD**: depends on courses for the course select.
6. **Students CRUD and CSV import**: accept only `.csv` files, show upload progress, and display the result table.
7. **Grades CRUD**: student and discipline pickers (autocompletes fed by the list endpoints) and a grade input limited to 0–10 with step 0.1.
8. **Detail pages**: course → disciplines, the discipline gradebook, and the student report card.
9. **Dashboard**: averages and counts calculated on the client.
10. **Polish**: loading and empty states, error messages from the interceptor, success toasts, responsive tables, dark mode via the existing theme service. UI text in pt-BR (the domain terms `ra`, `codClass` suggest a Brazilian audience), or set up i18n.

## 7. Cross-cutting rules

- **Form validation copies the spec exactly**: required fields, `maxLength` limits (255, 20, 10, 100), grade min 0 / max 10, and `courseId` required on disciplines.
- **PATCH sends only changed fields**, and never sends an empty string, because update requests have `minLength: 1`. If a user clears an optional field like `description`, the API can't accept it; keep the old value and tell the user, or ask the backend to allow clearing.
- **Course edit never sends `createBy`.** It isn't in `CoursesUpdateRequest`.
- **State**: a signal-based store per page, or just service calls and `toSignal`. The data is small and not paginated, so filter and sort it on the client.
- **Deletes**: always ask for confirmation. Warn when deleting a course that has disciplines, or a student or discipline that has grades, until the backend confirms the cascade behavior.
- **Dates**: show `created` and `updated` with `DatePipe` in the `pt-BR` locale.

## 8. Testing

- Unit tests for the services, the validators and the grade pipe.
- Component tests for the forms (validation, PATCH diffing) and the import dialog.
- Optional end-to-end tests with Playwright, run against the real backend on port 8080.
