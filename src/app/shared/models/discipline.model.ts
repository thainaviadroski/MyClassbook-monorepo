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
  /** 0 to 10 */
  finalGrade?: number;
  /** 0 to 10 */
  examGrade?: number;
  /** 0 to 10 */
  academicWorksGrade?: number;
}

/**
 * DisciplinesUpdateRequest (PATCH, all fields optional).
 * A grade sent as null clears it.
 */
export type DisciplineUpdateRequest = Partial<
  Pick<DisciplineCreateRequest, 'discipline' | 'courseId' | 'codClass' | 'academicTerm'>
> & {
  finalGrade?: number | null;
  examGrade?: number | null;
  academicWorksGrade?: number | null;
};
