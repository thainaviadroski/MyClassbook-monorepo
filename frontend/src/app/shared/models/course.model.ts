import { Discipline } from './discipline.model';

/** CoursesResponse */
export interface Course {
  id: number;
  course: string;
  university: string;
  createBy: string;
  /** ISO 8601 date-time */
  created: string;
  /** ISO 8601 date-time */
  updated?: string;
}

/** CoursesWithDisciplinesResponse (GET /api/v1/courses) */
export interface CourseWithDisciplines extends Course {
  disciplines: Discipline[];
}

/** CoursesCreateRequest */
export interface CourseCreateRequest {
  /** max 255 */
  course: string;
  /** max 255 */
  university: string;
  /** max 255 */
  createBy: string;
}

/** CoursesUpdateRequest (PATCH, all fields optional) */
export type CourseUpdateRequest = Partial<Pick<CourseCreateRequest, 'course' | 'university'>>;
