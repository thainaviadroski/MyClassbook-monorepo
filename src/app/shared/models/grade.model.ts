/** Kind of assessment a grade belongs to. */
export type GradeType = 'EXAM' | 'ASSIGNMENT' | 'PROJECT' | 'PARTICIPATION' | 'RECOVERY';

/** GradesResponse */
export interface Grade {
  id: number;
  studentId: number;
  studentName: string;
  disciplineId: number;
  discipline: string;
  /** Null for recovery. */
  period: number | null;
  /** Raw score for exams, points for other types. */
  grade: number;
  weightedGrade: number;
  /** Missing on grades created before the API had types. */
  type?: GradeType | null;
  description?: string;
  /** ISO 8601 date-time */
  created: string;
}

/** GradesCreateRequest */
interface GradeRequestFields {
  studentId: number;
  disciplineId: number;
  /** 0 to 10 */
  grade: number;
  /** max 100 */
  description?: string;
}

export type GradeCreateRequest = GradeRequestFields & (
  | { type: Exclude<GradeType, 'RECOVERY'>; period: number }
  | { type: 'RECOVERY'; period?: null }
);

/** GradesUpdateRequest (PATCH, all fields optional; description must not be empty) */
export type GradeUpdateRequest = Partial<GradeRequestFields & { type: GradeType; period: number | null }>;

/** Query params for GET /api/v1/grades */
export interface GradeFilter {
  studentId?: number;
  disciplineId?: number;
}
