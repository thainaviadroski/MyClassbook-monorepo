/** DisciplinesResponse */
export interface Discipline {
  id: number;
  discipline: string;
  courseId: number;
  course: string;
  codClass: string;
  /** ISO 8601 date-time */
  created: string;
}

/** DisciplinesCreateRequest */
export interface DisciplineCreateRequest {
  /** max 255 */
  discipline: string;
  courseId: number;
  /** max 10 */
  codClass: string;
}

/** DisciplinesUpdateRequest (PATCH, all fields optional) */
export type DisciplineUpdateRequest = Partial<DisciplineCreateRequest>;
