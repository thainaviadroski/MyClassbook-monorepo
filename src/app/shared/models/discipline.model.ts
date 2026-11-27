/** DisciplinesResponse */
export interface Discipline {
  id: number;
  discipline: string;
  courseId: number;
  /** Course name */
  course: string;
  codClass: string;
  /** e.g. "2026/2" */
  academicTerm: string;
  /** 0 to 10 */
  finalGrade?: number | null;
  /** 0 to 10 */
  examGrade?: number | null;
  /** 0 to 10 */
  academicWorksGrade?: number | null;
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
  /** Pattern ^\d{4}/[12]$, e.g. "2026/2" */
  academicTerm: string;
  /** Required, 0 to 10 */
  finalGrade: number;
  /** Required, 0 to 10 */
  examGrade: number;
  /** Required, 0 to 10 */
  academicWorksGrade: number;
}

/** DisciplinesUpdateRequest (PATCH, all fields optional; omitted fields are unchanged). */
export type DisciplineUpdateRequest = Partial<DisciplineCreateRequest>;

/** Query filters of GET /disciplines. */
export interface DisciplineFilters {
  discipline?: string;
  academicTerm?: string;
  courseId?: number;
}
