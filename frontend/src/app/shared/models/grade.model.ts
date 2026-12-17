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
  /**
   * Value typed: raw score (0 to 10) for exams, points for works without a formula,
   * the formula's input for works with one.
   */
  grade: number;
  /**
   * What the grade adds to the period, rounded up to 1 decimal. EXAM: grade × examGrade / 10;
   * works with a formula: the formula's result; other types: equal to grade.
   */
  weightedGrade: number;
  /** Missing on grades created before the API had types. */
  type?: GradeType | null;
  /** Custom formula of an academic work; null or missing: the grade counts as is. Never set on EXAM/RECOVERY. */
  formula?: string | null;
  /**
   * Written part + presentation of an academic work; grade is then the score the API calculated
   * from them (0 to 10). Null or missing for grades typed directly.
   */
  composition?: GradeComposition | null;
  description?: string;
  /** ISO 8601 date-time */
  created: string;
}

/** Which parts of a composite work must be done; a required part not done makes the work worth 0. */
export type WorkRequirementMode = 'BOTH_REQUIRED' | 'WRITTEN_REQUIRED_ONLY' | 'PRESENTATION_REQUIRED_ONLY';

/**
 * What happens when the optional part is not done: FIXED_WEIGHT counts it as 0 with its weight,
 * REDISTRIBUTE_TO_PRESENT gives the part done 100% of the weight.
 */
export type MissingPartPolicy = 'FIXED_WEIGHT' | 'REDISTRIBUTE_TO_PRESENT';

/** Settings of a composite work, shared by the grades of a column: the composition without its scores. */
export interface CompositionConfig {
  /** Not negative, up to 4 decimals, not both 0. Weights that don't add up to 1 are normalized. */
  writtenWeight: number;
  presentationWeight: number;
  requirementMode: WorkRequirementMode;
  /** Required with the "…_ONLY" modes, rejected (422) with BOTH_REQUIRED. */
  missingPartPolicy?: MissingPartPolicy | null;
  /** A 0 in a required part zeroes the work. Default false. */
  zeroCountsAsMissing?: boolean;
}

/** GradeCompositionRequest. On PATCH it replaces the whole object, so every field is sent. */
export interface GradeCompositionInput extends CompositionConfig {
  /** 0 to 10 with up to 2 decimals; null: not delivered (not the same as 0). */
  writtenScore: number | null;
  /** 0 to 10 with up to 2 decimals; null: not presented (not the same as 0). */
  presentationScore: number | null;
}

export type CompositionOutcome =
  | 'WEIGHTED'
  | 'ZEROED_REQUIRED_MISSING'
  | 'ZEROED_REQUIRED_SCORE_ZERO'
  | 'OPTIONAL_MISSING_FIXED_WEIGHT'
  | 'OPTIONAL_MISSING_REDISTRIBUTED';

/** GradeCompositionResponse: the inputs and how the API calculated the grade from them. */
export interface GradeComposition extends GradeCompositionInput {
  outcome: CompositionOutcome;
  /** Weights the parts actually had (after normalization and redistribution; 0 when zeroed). */
  effectiveWrittenWeight: number;
  effectivePresentationWeight: number;
  weightsNormalized: boolean;
  /** Explanation in English, not shown: see outcomeLabel(). */
  reason?: string;
}

/** GradesCreateRequest */
interface GradeRequestFields {
  studentId: number;
  disciplineId: number;
  /** max 100 */
  description?: string;
}

/** Types that take a custom formula. */
export type AcademicWorkType = 'ASSIGNMENT' | 'PROJECT' | 'PARTICIPATION';

/** A work takes either its grade (0 to 10) or its composition, never both (422). */
type WorkGradeValue =
  | { grade: number; composition?: never }
  | { grade?: never; composition: GradeCompositionInput };

export type GradeCreateRequest = GradeRequestFields & (
  | ({ type: AcademicWorkType; period: number; /** max 200 chars */ formula?: string | null } & WorkGradeValue)
  | { type: 'EXAM'; period: number; formula?: never; /** 0 to 10 */ grade: number; composition?: never }
  | { type: 'RECOVERY'; period?: null; formula?: never; grade: number; composition?: never }
);

/**
 * GradesUpdateRequest (PATCH, all fields optional; description must not be empty).
 * formula: omitted keeps it, "" removes it, any other text replaces it.
 * composition replaces the whole object; grade is rejected (422) on a composite work.
 */
export type GradeUpdateRequest = Partial<GradeRequestFields & {
  grade: number;
  type: GradeType;
  period: number | null;
  formula: string;
  composition: GradeCompositionInput;
}>;

/** Query params for GET /api/v1/grades */
export interface GradeFilter {
  studentId?: number;
  disciplineId?: number;
}
