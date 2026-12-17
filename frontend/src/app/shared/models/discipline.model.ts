export type DisciplineDuration = 'SEMESTER' | 'ANNUAL';
export type GradePeriodType = 'SEMESTER' | 'TRIMESTER' | 'BIMONTHLY';

export const DISCIPLINE_DURATION_LABELS: Record<DisciplineDuration, string> = {
  SEMESTER: 'Semestral',
  ANNUAL: 'Anual',
};

export const GRADE_PERIOD_LABELS: Record<GradePeriodType, string> = {
  SEMESTER: 'Semestre',
  TRIMESTER: 'Trimestre',
  BIMONTHLY: 'Bimestre',
};

export interface GradeDistributionRequest {
  periodType: GradePeriodType;
  period: number;
  finalGrade: number;
  examGrade: number;
  academicWorksGrade: number;
}

export interface GradeDistribution extends GradeDistributionRequest {
  id: number;
}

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
  duration: DisciplineDuration;
  recoveryGrade: number;
  gradeDistributions: GradeDistribution[];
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
  duration: DisciplineDuration;
  recoveryGrade: number;
  /** Omit to use the API defaults on create. On PATCH this replaces the entire distribution. */
  gradeDistributions?: GradeDistributionRequest[];
}

export interface PeriodFinalGrade {
  periodType: GradePeriodType;
  period: number;
  examScore: number | null;
  examGrade: number;
  maxExamGrade: number;
  academicWorksGrade: number;
  maxAcademicWorksGrade: number;
  finalGrade: number;
  maxFinalGrade: number;
}

export interface StudentFinalGrade {
  studentId: number;
  studentName: string;
  disciplineId: number;
  discipline: string;
  periods: PeriodFinalGrade[];
  average: number;
  recoveryRequired: boolean;
  recoveryGrade: number | null;
  maxRecoveryGrade: number;
  finalGrade: number;
}

/** DisciplinesUpdateRequest (PATCH, all fields optional; omitted fields are unchanged). */
export type DisciplineUpdateRequest = Partial<DisciplineCreateRequest>;

/** Query filters of GET /disciplines. */
export interface DisciplineFilters {
  discipline?: string;
  academicTerm?: string;
  courseId?: number;
}
