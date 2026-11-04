/** DisciplinesResponse */
export interface Discipline {
  id: number;
  discipline: string;
  course: string;
  codClass: string;
  /** ISO 8601 date-time */
  created: string;
}

/** DisciplinesCreateRequest */
export interface DisciplineCreateRequest {
  /** max 255 */
  discipline: string;
  /** max 255 */
  course: string;
  /** max 10 */
  codClass: string;
}

/** DisciplinesUpdateRequest (PATCH, all fields optional) */
export type DisciplineUpdateRequest = Partial<DisciplineCreateRequest>;
