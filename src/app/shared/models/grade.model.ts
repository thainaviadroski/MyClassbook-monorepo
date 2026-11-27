/** Kind of assessment a grade belongs to. */
export type GradeType = 'EXAM' | 'ASSIGNMENT' | 'PROJECT' | 'PARTICIPATION' | 'RECOVERY';

/** GradesResponse */
export interface Grade {
  id: number;
  studentId: number;
  studentName: string;
  disciplineId: number;
  discipline: string;
  grade: number;
  /** Missing on grades created before the API had types. */
  type?: GradeType | null;
  description?: string;
  /** ISO 8601 date-time */
  created: string;
}

/** GradesCreateRequest */
export interface GradeCreateRequest {
  studentId: number;
  disciplineId: number;
  /** 0 to 10 */
  grade: number;
  type: GradeType;
  /** max 100 */
  description?: string;
}

/** GradesUpdateRequest (PATCH, all fields optional; description must not be empty) */
export type GradeUpdateRequest = Partial<GradeCreateRequest>;

/** Query params for GET /api/v1/grades */
export interface GradeFilter {
  studentId?: number;
  disciplineId?: number;
}
