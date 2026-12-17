import { MissingPartPolicy, WorkRequirementMode } from '../models';
import {
  WorkGradeInput,
  calculateWorkGrade,
  configSummary,
  outcomeLabel,
  parseDecimal,
  workGradeError,
} from './work-grade';

/** Same cases as WorkGradeCalculatorTest.java in the API, to keep both calculators in step. */
describe('calculateWorkGrade', () => {
  function input(
    written: number | null,
    presentation: number | null,
    mode: WorkRequirementMode | null,
    policy: MissingPartPolicy | null = null,
    zeroCountsAsMissing = false,
    writtenWeight: number | null = 0.6,
    presentationWeight: number | null = 0.4,
  ): WorkGradeInput {
    return {
      writtenScore: written,
      presentationScore: presentation,
      writtenWeight,
      presentationWeight,
      requirementMode: mode,
      missingPartPolicy: policy,
      zeroCountsAsMissing,
    };
  }

  const calc = (...args: Parameters<typeof input>) => calculateWorkGrade(input(...args));

  describe('BOTH_REQUIRED', () => {
    it('averages both parts with their weights', () => {
      for (const [written, presentation, expected] of [
        [8, 6, 7.2], [10, 10, 10], [0, 10, 4], [10, 0, 6], [0, 0, 0], [7.33, 8.47, 7.79],
      ]) {
        const result = calc(written, presentation, 'BOTH_REQUIRED');
        expect(result.finalScore).withContext(`${written} / ${presentation}`).toBe(expected);
        expect(result.outcome).toBe('WEIGHTED');
        expect(result.effectiveWrittenWeight).toBe(0.6);
        expect(result.effectivePresentationWeight).toBe(0.4);
        expect(result.weightsNormalized).toBeFalse();
      }
    });

    it('zeroes the work when a part is missing', () => {
      for (const [written, presentation] of [[null, 9], [9, null], [null, null]]) {
        const result = calc(written, presentation, 'BOTH_REQUIRED');
        expect(result.finalScore).toBe(0);
        expect(result.outcome).toBe('ZEROED_REQUIRED_MISSING');
        expect(result.effectiveWrittenWeight).toBe(0);
        expect(result.effectivePresentationWeight).toBe(0);
      }
    });

    it('takes a 0 as a low score when zeroCountsAsMissing is off', () => {
      const result = calc(10, 0, 'BOTH_REQUIRED');
      expect(result.finalScore).toBe(6);
      expect(result.outcome).toBe('WEIGHTED');
    });

    it('zeroes the work for a 0 in a required part when zeroCountsAsMissing is on', () => {
      expect(calc(10, 0, 'BOTH_REQUIRED', null, true).outcome).toBe('ZEROED_REQUIRED_SCORE_ZERO');
      expect(calc(0, 10, 'BOTH_REQUIRED', null, true).finalScore).toBe(0);
    });

    it('reports a missing part before the zero rule', () => {
      expect(calc(null, 0, 'BOTH_REQUIRED', null, true).outcome).toBe('ZEROED_REQUIRED_MISSING');
    });
  });

  describe('WRITTEN_REQUIRED_ONLY', () => {
    it('follows the policy when the presentation is missing', () => {
      expect(calc(8, null, 'WRITTEN_REQUIRED_ONLY', 'FIXED_WEIGHT')).toEqual({
        finalScore: 4.8,
        outcome: 'OPTIONAL_MISSING_FIXED_WEIGHT',
        effectiveWrittenWeight: 0.6,
        effectivePresentationWeight: 0.4,
        weightsNormalized: false,
      });
      expect(calc(8, null, 'WRITTEN_REQUIRED_ONLY', 'REDISTRIBUTE_TO_PRESENT')).toEqual({
        finalScore: 8,
        outcome: 'OPTIONAL_MISSING_REDISTRIBUTED',
        effectiveWrittenWeight: 1,
        effectivePresentationWeight: 0,
        weightsNormalized: false,
      });
    });

    it('zeroes the work when the written part is missing, whatever the policy', () => {
      for (const policy of ['FIXED_WEIGHT', 'REDISTRIBUTE_TO_PRESENT'] as const) {
        const result = calc(null, 10, 'WRITTEN_REQUIRED_ONLY', policy);
        expect(result.finalScore).toBe(0);
        expect(result.outcome).toBe('ZEROED_REQUIRED_MISSING');
      }
    });

    it('weighs a presentation graded 0 instead of redistributing it', () => {
      for (const policy of ['FIXED_WEIGHT', 'REDISTRIBUTE_TO_PRESENT'] as const) {
        const result = calc(8, 0, 'WRITTEN_REQUIRED_ONLY', policy, true);
        expect(result.finalScore).toBe(4.8);
        expect(result.outcome).toBe('WEIGHTED');
      }
    });

    it('zeroes a written part graded 0 only with zeroCountsAsMissing', () => {
      expect(calc(0, 10, 'WRITTEN_REQUIRED_ONLY', 'FIXED_WEIGHT').finalScore).toBe(4);
      expect(calc(0, 10, 'WRITTEN_REQUIRED_ONLY', 'FIXED_WEIGHT', true).outcome).toBe('ZEROED_REQUIRED_SCORE_ZERO');
    });

    it('averages both parts when both are done', () => {
      const result = calc(8, 6, 'WRITTEN_REQUIRED_ONLY', 'REDISTRIBUTE_TO_PRESENT');
      expect(result.finalScore).toBe(7.2);
      expect(result.outcome).toBe('WEIGHTED');
    });

    it('reports the required written part missing when nothing was done', () => {
      expect(calc(null, null, 'WRITTEN_REQUIRED_ONLY', 'REDISTRIBUTE_TO_PRESENT').outcome).toBe('ZEROED_REQUIRED_MISSING');
    });
  });

  describe('PRESENTATION_REQUIRED_ONLY', () => {
    it('follows the policy when the written part is missing', () => {
      const fixed = calc(null, 9, 'PRESENTATION_REQUIRED_ONLY', 'FIXED_WEIGHT');
      expect(fixed.finalScore).toBe(3.6);
      expect(fixed.outcome).toBe('OPTIONAL_MISSING_FIXED_WEIGHT');
      expect([fixed.effectiveWrittenWeight, fixed.effectivePresentationWeight]).toEqual([0.6, 0.4]);

      const redistributed = calc(null, 9, 'PRESENTATION_REQUIRED_ONLY', 'REDISTRIBUTE_TO_PRESENT');
      expect(redistributed.finalScore).toBe(9);
      expect(redistributed.outcome).toBe('OPTIONAL_MISSING_REDISTRIBUTED');
      expect([redistributed.effectiveWrittenWeight, redistributed.effectivePresentationWeight]).toEqual([0, 1]);
    });

    it('zeroes the work when the presentation is missing, whatever the policy', () => {
      for (const policy of ['FIXED_WEIGHT', 'REDISTRIBUTE_TO_PRESENT'] as const) {
        expect(calc(10, null, 'PRESENTATION_REQUIRED_ONLY', policy).outcome).toBe('ZEROED_REQUIRED_MISSING');
      }
    });

    it('weighs a written part graded 0 instead of redistributing it', () => {
      for (const policy of ['FIXED_WEIGHT', 'REDISTRIBUTE_TO_PRESENT'] as const) {
        const result = calc(0, 9, 'PRESENTATION_REQUIRED_ONLY', policy, true);
        expect(result.finalScore).toBe(3.6);
        expect(result.outcome).toBe('WEIGHTED');
      }
    });

    it('zeroes a presentation graded 0 only with zeroCountsAsMissing', () => {
      expect(calc(10, 0, 'PRESENTATION_REQUIRED_ONLY', 'FIXED_WEIGHT').finalScore).toBe(6);
      expect(calc(10, 0, 'PRESENTATION_REQUIRED_ONLY', 'FIXED_WEIGHT', true).outcome).toBe('ZEROED_REQUIRED_SCORE_ZERO');
    });

    it('reaches 10 with only the presentation, redistributed', () => {
      expect(calc(null, 10, 'PRESENTATION_REQUIRED_ONLY', 'REDISTRIBUTE_TO_PRESENT').finalScore).toBe(10);
    });
  });

  describe('weights', () => {
    it('normalizes weights that do not add up to 1 (3 / 2 → 0.6 / 0.4)', () => {
      expect(calc(8, 6, 'BOTH_REQUIRED', null, false, 3, 2)).toEqual({
        finalScore: 7.2,
        outcome: 'WEIGHTED',
        effectiveWrittenWeight: 0.6,
        effectivePresentationWeight: 0.4,
        weightsNormalized: true,
      });
    });

    it('applies normalized weights with FIXED_WEIGHT too', () => {
      expect(calc(10, null, 'WRITTEN_REQUIRED_ONLY', 'FIXED_WEIGHT', false, 70, 30).finalScore).toBe(7);
    });

    it('keeps full precision with periodic weights until the half-up rounding', () => {
      expect(calc(9, 6, 'BOTH_REQUIRED', null, false, 1, 2).finalScore).toBe(7);
      expect(calc(8, 7, 'BOTH_REQUIRED', null, false, 1, 2).finalScore).toBe(7.33);
      expect(calc(7.25, 7.26, 'BOTH_REQUIRED', null, false, 1, 1).finalScore).toBe(7.26);
      expect(calc(8, 7, 'BOTH_REQUIRED', null, false, 1, 2).effectiveWrittenWeight).toBe(0.3333);
    });

    it('allows a weight of 0: that part does not count', () => {
      expect(calc(8, 2, 'BOTH_REQUIRED', null, false, 1, 0).finalScore).toBe(8);
    });

    it('rejects negative, missing or all-zero weights', () => {
      for (const [written, presentation, message] of [
        [-0.1, 1.1, 'não pode ser negativo'],
        [0.5, -0.5, 'não pode ser negativo'],
        [0, 0, 'não podem ser os dois 0'],
        [null, 1, 'Informe o peso da escrita'],
        [1, null, 'Informe o peso da apresentação'],
      ] as const) {
        expect(() => calc(8, 6, 'BOTH_REQUIRED', null, false, written, presentation)).toThrowError(new RegExp(message));
      }
    });
  });

  describe('invalid input', () => {
    it('rejects scores outside 0 to 10', () => {
      for (const [written, presentation, part] of [
        [-0.01, 5, 'escrita'], [10.01, 5, 'escrita'], [5, -1, 'apresentação'], [5, 10.5, 'apresentação'],
      ] as const) {
        expect(workGradeError(input(written, presentation, 'BOTH_REQUIRED'))).toBe(`A nota da ${part} vai de 0 a 10.`);
      }
    });

    it('rejects scores with more than 2 decimals and weights with more than 4', () => {
      expect(workGradeError(input(7.255, 5, 'BOTH_REQUIRED'))).toContain('até duas casas decimais');
      expect(workGradeError(input(7, 5, 'BOTH_REQUIRED', null, false, 0.12345, 1))).toContain('até quatro casas decimais');
      expect(workGradeError(input(7, 5, 'BOTH_REQUIRED', null, false, 0.1234, 1))).toBeNull();
    });

    it('requires a mode', () => {
      expect(workGradeError(input(8, 6, null))).toBe('Escolha quais etapas são obrigatórias.');
    });

    it('requires a missing-part policy when one part is optional', () => {
      for (const mode of ['WRITTEN_REQUIRED_ONLY', 'PRESENTATION_REQUIRED_ONLY'] as const) {
        expect(workGradeError(input(8, 6, mode))).toContain('etapa opcional');
      }
    });

    it('rejects a missing-part policy with BOTH_REQUIRED', () => {
      expect(workGradeError(input(8, 6, 'BOTH_REQUIRED', 'FIXED_WEIGHT'))).toContain('duas etapas obrigatórias');
    });

    it('validates before zeroing (invalid input never yields a 0)', () => {
      expect(() => calc(null, 11, 'BOTH_REQUIRED')).toThrowError(/vai de 0 a 10/);
    });
  });
});

describe('work grade helpers', () => {
  it('labels every outcome in Portuguese', () => {
    expect(outcomeLabel('WEIGHTED')).toBe('Média ponderada');
    expect(outcomeLabel('ZEROED_REQUIRED_MISSING')).toBe('Zerada: etapa obrigatória não realizada');
    expect(outcomeLabel('ZEROED_REQUIRED_SCORE_ZERO')).toBe('Zerada: nota 0 em etapa obrigatória');
    expect(outcomeLabel('OPTIONAL_MISSING_FIXED_WEIGHT')).toBe('Etapa opcional não realizada (conta 0 no peso)');
    expect(outcomeLabel('OPTIONAL_MISSING_REDISTRIBUTED')).toBe('Etapa opcional não realizada (peso redistribuído)');
  });

  it('summarizes a configuration', () => {
    const config = {
      writtenWeight: 3,
      presentationWeight: 2,
      requirementMode: 'WRITTEN_REQUIRED_ONLY',
      missingPartPolicy: 'REDISTRIBUTE_TO_PRESENT',
    } as const;
    expect(configSummary(config, 'en-US')).toBe('Escrita 60% · Apresentação 40% · Escrita obrigatória · Redistribui');
    expect(configSummary(config, 'en-US', 'grade / 10 * academicWorksGrade')).toContain('· fórmula');
  });

  it('parses numbers typed with a decimal comma', () => {
    expect(parseDecimal(' 7,5 ')).toBe(7.5);
    expect(parseDecimal('')).toBeNull();
    expect(parseDecimal('abc')).toBeNaN();
    expect(parseDecimal('1,2,3')).toBeNaN();
  });
});
