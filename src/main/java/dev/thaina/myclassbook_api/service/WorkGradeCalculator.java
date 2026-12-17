package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy;
import dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Grade (0 to 10) of an academic work made of a written part and a presentation. Pure: no framework, no database.
 * <ul>
 *   <li><b>Missing vs 0.</b> A {@code null} score means the part was not done (not delivered / not presented).
 *       A score of 0 is a grade like any other, except that, with {@code zeroCountsAsMissing}, a 0 in a
 *       <i>required</i> part also zeroes the work. A 0 in an optional part never triggers the missing-part policy.</li>
 *   <li><b>Weights.</b> Not negative and not both 0; when they do not add up to 1 they are normalized
 *       (each one divided by their sum).</li>
 *   <li><b>Required part missing</b> (see {@link WorkRequirementMode}): the work is worth 0.</li>
 *   <li><b>Optional part missing</b> (see {@link MissingPartPolicy}): FIXED_WEIGHT counts it as 0 with its weight;
 *       REDISTRIBUTE_TO_PRESENT gives the done part 100% of the weight.</li>
 *   <li>Otherwise: written × writtenWeight + presentation × presentationWeight.</li>
 * </ul>
 * The final score is rounded half up to 2 decimals (the precision of {@code grades.grade}).
 */
public final class WorkGradeCalculator {

    public static final BigDecimal MIN_SCORE = BigDecimal.ZERO;
    public static final BigDecimal MAX_SCORE = BigDecimal.TEN;
    public static final int SCALE = 2;
    // Precision of the effective weights shown in the breakdown
    private static final int WEIGHT_SCALE = 4;

    private WorkGradeCalculator() {
    }

    /**
     * @param writtenScore      0 to 10, or null when the written part was not delivered
     * @param presentationScore 0 to 10, or null when the presentation was not done
     * @param missingPartPolicy required unless the mode is BOTH_REQUIRED, where it must be null
     */
    public record Input(BigDecimal writtenScore, BigDecimal presentationScore,
                        BigDecimal writtenWeight, BigDecimal presentationWeight,
                        WorkRequirementMode mode, MissingPartPolicy missingPartPolicy,
                        boolean zeroCountsAsMissing) {
    }

    public enum Outcome {
        // Both parts done (or the optional one graded 0): weighted average
        WEIGHTED,
        // A required part was not done: the work is worth 0
        ZEROED_REQUIRED_MISSING,
        // A required part got 0 and zeroCountsAsMissing is on: the work is worth 0
        ZEROED_REQUIRED_SCORE_ZERO,
        // The optional part was not done and counts as 0 with its weight
        OPTIONAL_MISSING_FIXED_WEIGHT,
        // The optional part was not done and the done part takes 100% of the weight
        OPTIONAL_MISSING_REDISTRIBUTED
    }

    /**
     * @param effectiveWrittenWeight      weight the written part actually had in the final score (after
     *                                    normalization and redistribution; 0 when the work was zeroed)
     * @param effectivePresentationWeight same, for the presentation
     * @param weightsNormalized           whether the weights given did not add up to 1 and were normalized
     */
    public record Result(BigDecimal finalScore, Outcome outcome,
                         BigDecimal effectiveWrittenWeight, BigDecimal effectivePresentationWeight,
                         boolean weightsNormalized, String reason) {
    }

    public static class InvalidWorkGradeException extends BusinessRuleException {
        public InvalidWorkGradeException(String message) {
            super(message);
        }
    }

    public static Result calculate(Input input) {
        validate(input);

        BigDecimal sum = input.writtenWeight().add(input.presentationWeight());
        boolean normalized = sum.compareTo(BigDecimal.ONE) != 0;
        BigDecimal writtenWeight = normalized
                ? input.writtenWeight().divide(sum, MathContext.DECIMAL64) : input.writtenWeight();
        BigDecimal presentationWeight = normalized
                ? input.presentationWeight().divide(sum, MathContext.DECIMAL64) : input.presentationWeight();

        WorkRequirementMode mode = input.mode();
        BigDecimal written = input.writtenScore();
        BigDecimal presentation = input.presentationScore();

        // 1. Required parts
        if (mode.requiresWritten() && written == null) {
            return zeroed(Outcome.ZEROED_REQUIRED_MISSING, normalized, "Written part is required and was not delivered");
        }
        if (mode.requiresPresentation() && presentation == null) {
            return zeroed(Outcome.ZEROED_REQUIRED_MISSING, normalized, "Presentation is required and was not done");
        }
        if (input.zeroCountsAsMissing()) {
            if (mode.requiresWritten() && written.signum() == 0) {
                return zeroed(Outcome.ZEROED_REQUIRED_SCORE_ZERO, normalized,
                        "Written part is required and got 0, which counts as not delivered");
            }
            if (mode.requiresPresentation() && presentation.signum() == 0) {
                return zeroed(Outcome.ZEROED_REQUIRED_SCORE_ZERO, normalized,
                        "Presentation is required and got 0, which counts as not done");
            }
        }

        // 2. Optional part not done (the required one is there, checked above)
        if (written == null || presentation == null) {
            boolean writtenDone = written != null;
            BigDecimal doneScore = writtenDone ? written : presentation;
            String done = writtenDone ? "written part" : "presentation";
            String missing = writtenDone ? "Presentation not done" : "Written part not delivered";

            if (input.missingPartPolicy() == MissingPartPolicy.REDISTRIBUTE_TO_PRESENT) {
                return result(doneScore, Outcome.OPTIONAL_MISSING_REDISTRIBUTED,
                        writtenDone ? BigDecimal.ONE : BigDecimal.ZERO,
                        writtenDone ? BigDecimal.ZERO : BigDecimal.ONE,
                        normalized, missing + "; " + done + " takes 100% of the weight");
            }
            BigDecimal doneWeight = writtenDone ? writtenWeight : presentationWeight;
            return result(doneScore.multiply(doneWeight), Outcome.OPTIONAL_MISSING_FIXED_WEIGHT,
                    writtenWeight, presentationWeight, normalized,
                    missing + "; it counts as 0 and the " + done + " keeps its weight");
        }

        // 3. Both parts done
        BigDecimal score = written.multiply(writtenWeight).add(presentation.multiply(presentationWeight));
        return result(score, Outcome.WEIGHTED, writtenWeight, presentationWeight, normalized,
                "Weighted average of the written part and the presentation");
    }

    private static void validate(Input input) {
        if (input.mode() == null) {
            throw new InvalidWorkGradeException("requirementMode is required");
        }
        ensureScore("writtenScore", input.writtenScore());
        ensureScore("presentationScore", input.presentationScore());
        ensureWeight("writtenWeight", input.writtenWeight());
        ensureWeight("presentationWeight", input.presentationWeight());
        if (input.writtenWeight().add(input.presentationWeight()).signum() == 0) {
            throw new InvalidWorkGradeException("writtenWeight and presentationWeight cannot both be 0");
        }
        if (input.mode() == WorkRequirementMode.BOTH_REQUIRED) {
            if (input.missingPartPolicy() != null) {
                throw new InvalidWorkGradeException("missingPartPolicy does not apply to BOTH_REQUIRED: "
                        + "a missing part always makes the work worth 0");
            }
        } else if (input.missingPartPolicy() == null) {
            throw new InvalidWorkGradeException("missingPartPolicy is required for " + input.mode()
                    + " (FIXED_WEIGHT or REDISTRIBUTE_TO_PRESENT)");
        }
    }

    private static void ensureScore(String name, BigDecimal score) {
        if (score != null && (score.compareTo(MIN_SCORE) < 0 || score.compareTo(MAX_SCORE) > 0)) {
            throw new InvalidWorkGradeException(name + " must be between " + MIN_SCORE + " and " + MAX_SCORE
                    + " (or null when the part was not done), got " + score);
        }
    }

    private static void ensureWeight(String name, BigDecimal weight) {
        if (weight == null) {
            throw new InvalidWorkGradeException(name + " is required");
        }
        if (weight.signum() < 0) {
            throw new InvalidWorkGradeException(name + " cannot be negative, got " + weight);
        }
    }

    private static Result zeroed(Outcome outcome, boolean normalized, String reason) {
        return result(BigDecimal.ZERO, outcome, BigDecimal.ZERO, BigDecimal.ZERO, normalized, reason);
    }

    private static Result result(BigDecimal score, Outcome outcome, BigDecimal writtenWeight,
                                 BigDecimal presentationWeight, boolean normalized, String reason) {
        return new Result(score.setScale(SCALE, RoundingMode.HALF_UP), outcome,
                writtenWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                presentationWeight.setScale(WEIGHT_SCALE, RoundingMode.HALF_UP),
                normalized, reason);
    }
}
