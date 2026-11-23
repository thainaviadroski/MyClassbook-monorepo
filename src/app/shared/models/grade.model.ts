/** GradesResponse */
export interface Grade {
  id: number;
  studentId: number;
  studentName: string;
  disciplineId: number;
  discipline: string;
  grade: number;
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
  /** max 100 */
  description?: string;
}

/** GradesUpdateRequest (PATCH, all fields optional) */
export type GradeUpdateRequest = Partial<Pick<GradeCreateRequest, 'grade' | 'description'>>;

/** Query params for GET /api/v1/grades */
export interface GradeFilter {
  studentId?: number;
  disciplineId?: number;
}
