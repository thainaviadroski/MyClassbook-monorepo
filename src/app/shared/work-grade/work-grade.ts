import {
  CompositionConfig,
  CompositionOutcome,
  GradeCompositionInput,
  MissingPartPolicy,
  WorkRequirementMode,
} from '../models';

/**
 * Client-side copy of the API's WorkGradeCalculator.java: the grade (0 to 10) of an academic work made
 * of a written part and a presentation. Used for previews and early validation only: the grade the API
 * returns is the source of truth.
 *
 * Rules, in order:
 *  1. validate the input;
 *  2. normalize the weights when they don't add up to 1;
 *  3. a required part not done (null) zeroes the work;
 *  4. with zeroCountsAsMissing, a 0 in a required part also zeroes it;
 *  5. an optional part not done follows the missing-part policy;
 *  6. otherwise, weighted average.
 * The score is rounded half up to 2 decimals. Scores are worked in hundredths and weights in
 * ten-thousandths, as integers, so the result is an exact fraction until that last rounding.
 */

/** Like GradeCompositionInput, but with the fields a form may still have empty. */
export interface WorkGradeInput extends Omit<GradeCompositionInput, 'writtenWeight' | 'presentationWeight' | 'requirementMode'> {
  writtenWeight: number | null;
  presentationWeight: number | null;
  requirementMode: WorkRequirementMode | null;
}

export interface WorkGradeResult {
  /** 0 to 10, 2 decimals. */
  finalScore: number;
  outcome: CompositionOutcome;
  /** Weight the part actually had (after normalization and redistribution; 0 when zeroed), 4 decimals. */
  effectiveWrittenWeight: number;
  effectivePresentationWeight: number;
  /** Whether the weights given did not add up to 1. */
  weightsNormalized: boolean;
}

export const WORK_SCORE_MAX = 10;
const SCORE_DECIMALS = 2;
const WEIGHT_DECIMALS = 4;

export const REQUIREMENT_MODE_LABELS: Record<WorkRequirementMode, string> = {
  BOTH_REQUIRED: 'Escrita e apresentação obrigatórias',
  WRITTEN_REQUIRED_ONLY: 'Só a escrita é obrigatória',
  PRESENTATION_REQUIRED_ONLY: 'Só a apresentação é obrigatória',
};

/** Short forms, for the column summary. */
const REQUIREMENT_MODE_SHORT: Record<WorkRequirementMode, string> = {
  BOTH_REQUIRED: 'Ambas obrigatórias',
  WRITTEN_REQUIRED_ONLY: 'Escrita obrigatória',
  PRESENTATION_REQUIRED_ONLY: 'Apresentação obrigatória',
};

export const MISSING_PART_POLICY_LABELS: Record<MissingPartPolicy, string> = {
  FIXED_WEIGHT: 'Conta 0 com o peso dela',
  REDISTRIBUTE_TO_PRESENT: 'O peso dela vai para a etapa realizada',
};

const MISSING_PART_POLICY_SHORT: Record<MissingPartPolicy, string> = {
  FIXED_WEIGHT: 'Peso fixo',
  REDISTRIBUTE_TO_PRESENT: 'Redistribui',
};

const OUTCOME_LABELS: Record<CompositionOutcome, string> = {
  WEIGHTED: 'Média ponderada',
  ZEROED_REQUIRED_MISSING: 'Zerada: etapa obrigatória não realizada',
  ZEROED_REQUIRED_SCORE_ZERO: 'Zerada: nota 0 em etapa obrigatória',
  OPTIONAL_MISSING_FIXED_WEIGHT: 'Etapa opcional não realizada (conta 0 no peso)',
  OPTIONAL_MISSING_REDISTRIBUTED: 'Etapa opcional não realizada (peso redistribuído)',
};

/** How the grade was worked out, in Portuguese (the API's reason is in English and is not shown). */
export function outcomeLabel(outcome: CompositionOutcome): string {
  return OUTCOME_LABELS[outcome];
}

/** Whether the outcome zeroed the work (as opposed to an optional part not done). */
export function isZeroedOutcome(outcome: CompositionOutcome): boolean {
  return outcome === 'ZEROED_REQUIRED_MISSING' || outcome === 'ZEROED_REQUIRED_SCORE_ZERO';
}

/** Why the input can't be calculated, in Portuguese, or null when it is valid. */
export function workGradeError(input: WorkGradeInput): string | null {
  const { requirementMode: mode, writtenWeight, presentationWeight, missingPartPolicy } = input;
  if (!mode) return 'Escolha quais etapas são obrigatórias.';
  const scoreError = partScoreError('escrita', input.writtenScore) ?? partScoreError('apresentação', input.presentationScore);
  if (scoreError) return scoreError;
  const weightError = weightValueError('escrita', writtenWeight) ?? weightValueError('apresentação', presentationWeight);
  if (weightError) return weightError;
  if (writtenWeight! + presentationWeight! === 0) return 'Os pesos da escrita e da apresentação não podem ser os dois 0.';
  if (mode === 'BOTH_REQUIRED') {
    if (missingPartPolicy) {
      return 'Com as duas etapas obrigatórias, não há etapa opcional: uma etapa não realizada sempre zera o trabalho.';
    }
  } else if (!missingPartPolicy) {
    return 'Escolha o que acontece quando a etapa opcional não for realizada.';
  }
  return null;
}

/** Calculates the work's grade like the API does. Throws an Error with workGradeError's message when invalid. */
export function calculateWorkGrade(input: WorkGradeInput): WorkGradeResult {
  const error = workGradeError(input);
  if (error) throw new Error(error);

  const mode = input.requirementMode!;
  // Exact integers: scores in hundredths, weights in ten-thousandths.
  const writtenWeight = toUnits(input.writtenWeight!, WEIGHT_DECIMALS);
  const presentationWeight = toUnits(input.presentationWeight!, WEIGHT_DECIMALS);
  const weightSum = writtenWeight + presentationWeight;
  const normalized = weightSum !== 10 ** WEIGHT_DECIMALS;
  const written = input.writtenScore == null ? null : toUnits(input.writtenScore, SCORE_DECIMALS);
  const presentation = input.presentationScore == null ? null : toUnits(input.presentationScore, SCORE_DECIMALS);
  const requiresWritten = mode !== 'PRESENTATION_REQUIRED_ONLY';
  const requiresPresentation = mode !== 'WRITTEN_REQUIRED_ONLY';

  const result = (outcome: CompositionOutcome, scoreNumerator: number, scoreDenominator: number,
    writtenShare: number, presentationShare: number, shareDenominator: number): WorkGradeResult => ({
    finalScore: divideHalfUp(scoreNumerator, scoreDenominator) / 10 ** SCORE_DECIMALS,
    outcome,
    effectiveWrittenWeight: weightShare(writtenShare, shareDenominator),
    effectivePresentationWeight: weightShare(presentationShare, shareDenominator),
    weightsNormalized: normalized,
  });
  const zeroed = (outcome: CompositionOutcome) => result(outcome, 0, 1, 0, 0, 1);

  // 1. Required parts
  if ((requiresWritten && written == null) || (requiresPresentation && presentation == null)) {
    return zeroed('ZEROED_REQUIRED_MISSING');
  }
  if (input.zeroCountsAsMissing && ((requiresWritten && written === 0) || (requiresPresentation && presentation === 0))) {
    return zeroed('ZEROED_REQUIRED_SCORE_ZERO');
  }

  // 2. Optional part not done (the required one is there, checked above)
  if (written == null || presentation == null) {
    const writtenDone = written != null;
    const done = (writtenDone ? written : presentation)!;
    if (input.missingPartPolicy === 'REDISTRIBUTE_TO_PRESENT') {
      return result('OPTIONAL_MISSING_REDISTRIBUTED', done, 1, writtenDone ? 1 : 0, writtenDone ? 0 : 1, 1);
    }
    const doneWeight = writtenDone ? writtenWeight : presentationWeight;
    return result('OPTIONAL_MISSING_FIXED_WEIGHT', done * doneWeight, weightSum,
      writtenWeight, presentationWeight, weightSum);
  }

  // 3. Both parts done
  return result('WEIGHTED', written * writtenWeight + presentation * presentationWeight, weightSum,
    writtenWeight, presentationWeight, weightSum);
}

/** The composition to send: the column's settings plus the two scores (missingPartPolicy only where it applies). */
export function compositionInput(
  config: CompositionConfig,
  writtenScore: number | null,
  presentationScore: number | null,
): GradeCompositionInput {
  return {
    writtenScore,
    presentationScore,
    writtenWeight: config.writtenWeight,
    presentationWeight: config.presentationWeight,
    requirementMode: config.requirementMode,
    ...(config.requirementMode !== 'BOTH_REQUIRED' && config.missingPartPolicy
      ? { missingPartPolicy: config.missingPartPolicy }
      : {}),
    zeroCountsAsMissing: !!config.zeroCountsAsMissing,
  };
}

/** The settings of a composition, without its scores and the API's breakdown. */
export function compositionConfig(composition: CompositionConfig): CompositionConfig {
  return {
    writtenWeight: composition.writtenWeight,
    presentationWeight: composition.presentationWeight,
    requirementMode: composition.requirementMode,
    missingPartPolicy: composition.requirementMode === 'BOTH_REQUIRED' ? null : composition.missingPartPolicy ?? null,
    zeroCountsAsMissing: !!composition.zeroCountsAsMissing,
  };
}

export function sameConfig(a: CompositionConfig, b: CompositionConfig): boolean {
  const x = compositionConfig(a);
  const y = compositionConfig(b);
  return x.writtenWeight === y.writtenWeight && x.presentationWeight === y.presentationWeight &&
    x.requirementMode === y.requirementMode && x.missingPartPolicy === y.missingPartPolicy &&
    x.zeroCountsAsMissing === y.zeroCountsAsMissing;
}

/** Normalized weights as percentages (written, presentation), or null when they can't be normalized. */
export function weightPercentages(writtenWeight: number, presentationWeight: number): [number, number] | null {
  const sum = writtenWeight + presentationWeight;
  if (!(writtenWeight >= 0) || !(presentationWeight >= 0) || !(sum > 0)) return null;
  const written = Math.round(writtenWeight / sum * 10000) / 100;
  return [written, Math.round((100 - written) * 100) / 100];
}

/** One-line summary, e.g. "Escrita 60% · Apresentação 40% · Escrita obrigatória · Redistribui". */
export function configSummary(config: CompositionConfig, locale: string, formula?: string | null): string {
  const percent = new Intl.NumberFormat(locale, { maximumFractionDigits: 2 });
  const [written, presentation] = weightPercentages(config.writtenWeight, config.presentationWeight) ?? [0, 0];
  const parts = [
    `Escrita ${percent.format(written)}%`,
    `Apresentação ${percent.format(presentation)}%`,
    REQUIREMENT_MODE_SHORT[config.requirementMode],
  ];
  if (config.requirementMode !== 'BOTH_REQUIRED' && config.missingPartPolicy) {
    parts.push(MISSING_PART_POLICY_SHORT[config.missingPartPolicy]);
  }
  if (config.zeroCountsAsMissing) parts.push('0 zera');
  if (formula) parts.push('fórmula');
  return parts.join(' · ');
}

/** Parses a number typed in a field: '' is null, a decimal comma is accepted, anything else invalid is NaN. */
export function parseDecimal(text: string): number | null {
  const normalized = text.trim().replace(',', '.');
  if (normalized === '') return null;
  return /^[+-]?(\d+\.?\d*|\.\d+)$/.test(normalized) ? Number(normalized) : NaN;
}

// ------------------------------------------------------------------ helpers

function partScoreError(part: string, score: number | null): string | null {
  if (score == null) return null;
  if (!Number.isFinite(score) || score < 0 || score > WORK_SCORE_MAX) return `A nota da ${part} vai de 0 a ${WORK_SCORE_MAX}.`;
  if (!hasDecimals(score, SCORE_DECIMALS)) return `A nota da ${part} aceita até duas casas decimais.`;
  return null;
}

function weightValueError(part: string, weight: number | null): string | null {
  if (weight == null) return `Informe o peso da ${part}.`;
  if (!Number.isFinite(weight)) return `O peso da ${part} deve ser um número.`;
  if (weight < 0) return `O peso da ${part} não pode ser negativo.`;
  if (!hasDecimals(weight, WEIGHT_DECIMALS)) return `O peso da ${part} aceita até quatro casas decimais.`;
  return null;
}

/** Whether value has at most `decimals` decimal places (tolerating floating-point noise). */
function hasDecimals(value: number, decimals: number): boolean {
  const scaled = value * 10 ** decimals;
  return Math.abs(scaled - Math.round(scaled)) < 1e-6;
}

function toUnits(value: number, decimals: number): number {
  return Math.round(value * 10 ** decimals);
}

/** numerator / denominator rounded half up, for non-negative integers. */
function divideHalfUp(numerator: number, denominator: number): number {
  return Math.floor((2 * numerator + denominator) / (2 * denominator));
}

function weightShare(share: number, total: number): number {
  return divideHalfUp(share * 10 ** WEIGHT_DECIMALS, total) / 10 ** WEIGHT_DECIMALS;
}
