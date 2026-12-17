package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy;
import dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator.Input;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator.InvalidWorkGradeException;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator.Outcome;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy.FIXED_WEIGHT;
import static dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy.REDISTRIBUTE_TO_PRESENT;
import static dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode.BOTH_REQUIRED;
import static dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode.PRESENTATION_REQUIRED_ONLY;
import static dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode.WRITTEN_REQUIRED_ONLY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkGradeCalculatorTest {

    // Null-safe BigDecimal: an empty CSV cell (or null) means the part was not done
    private static BigDecimal score(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value);
    }

    private static Result calc(String written, String presentation, WorkRequirementMode mode,
                               MissingPartPolicy policy, boolean zeroCountsAsMissing) {
        return calc(written, presentation, "0.6", "0.4", mode, policy, zeroCountsAsMissing);
    }

    private static Result calc(String written, String presentation, String writtenWeight, String presentationWeight,
                               WorkRequirementMode mode, MissingPartPolicy policy, boolean zeroCountsAsMissing) {
        return WorkGradeCalculator.calculate(new Input(score(written), score(presentation),
                score(writtenWeight), score(presentationWeight), mode, policy, zeroCountsAsMissing));
    }

    @Nested
    @DisplayName("BOTH_REQUIRED")
    class BothRequired {

        @ParameterizedTest(name = "written {0}, presentation {1} -> {2}")
        @DisplayName("Both parts done: weighted average (0.6 / 0.4)")
        @CsvSource(delimiter = ';', value = {
                "8; 6; 7.20",
                "10; 10; 10.00",
                "0; 10; 4.00",
                "10; 0; 6.00",
                "0; 0; 0.00",
                "7.33; 8.47; 7.79" })
        void bothDone(String written, String presentation, String expected) {
            Result result = calc(written, presentation, BOTH_REQUIRED, null, false);

            assertThat(result.finalScore()).isEqualByComparingTo(expected);
            assertThat(result.finalScore().scale()).isEqualTo(2);
            assertThat(result.outcome()).isEqualTo(Outcome.WEIGHTED);
            assertThat(result.effectiveWrittenWeight()).isEqualByComparingTo("0.6");
            assertThat(result.effectivePresentationWeight()).isEqualByComparingTo("0.4");
            assertThat(result.weightsNormalized()).isFalse();
        }

        @ParameterizedTest(name = "written [{0}], presentation [{1}]")
        @DisplayName("A missing part zeroes the work")
        @CsvSource(delimiter = ';', value = {
                "; 9",
                "9; ",
                "; " })
        void missingPartZeroes(String written, String presentation) {
            Result result = calc(written, presentation, BOTH_REQUIRED, null, false);

            assertThat(result.finalScore()).isEqualByComparingTo("0");
            assertThat(result.outcome()).isEqualTo(Outcome.ZEROED_REQUIRED_MISSING);
            assertThat(result.effectiveWrittenWeight()).isEqualByComparingTo("0");
            assertThat(result.effectivePresentationWeight()).isEqualByComparingTo("0");
            assertThat(result.reason()).contains("required");
        }

        @Test
        @DisplayName("A 0 is a low score when zeroCountsAsMissing is off")
        void zeroIsALowScoreByDefault() {
            Result result = calc("10", "0", BOTH_REQUIRED, null, false);

            assertThat(result.finalScore()).isEqualByComparingTo("6.00");
            assertThat(result.outcome()).isEqualTo(Outcome.WEIGHTED);
        }

        @ParameterizedTest(name = "written {0}, presentation {1}")
        @DisplayName("A 0 in a required part zeroes the work when zeroCountsAsMissing is on")
        @CsvSource(delimiter = ';', value = {
                "10; 0",
                "0; 10" })
        void zeroCountsAsMissing(String written, String presentation) {
            Result result = calc(written, presentation, BOTH_REQUIRED, null, true);

            assertThat(result.finalScore()).isEqualByComparingTo("0");
            assertThat(result.outcome()).isEqualTo(Outcome.ZEROED_REQUIRED_SCORE_ZERO);
            assertThat(result.reason()).contains("got 0");
        }

        @Test
        @DisplayName("A missing part wins over the zero rule: the outcome says it was not done")
        void missingIsReportedBeforeZero() {
            assertThat(calc(null, "0", BOTH_REQUIRED, null, true).outcome())
                    .isEqualTo(Outcome.ZEROED_REQUIRED_MISSING);
        }
    }

    @Nested
    @DisplayName("WRITTEN_REQUIRED_ONLY")
    class WrittenRequiredOnly {

        @ParameterizedTest(name = "{0}: presentation missing -> {1}")
        @DisplayName("Presentation not done follows the missing-part policy")
        @CsvSource(delimiter = ';', value = {
                "FIXED_WEIGHT; 4.80; 0.6; 0.4; OPTIONAL_MISSING_FIXED_WEIGHT",
                "REDISTRIBUTE_TO_PRESENT; 8.00; 1; 0; OPTIONAL_MISSING_REDISTRIBUTED" })
        void presentationMissing(MissingPartPolicy policy, String expected, String writtenWeight,
                                 String presentationWeight, Outcome outcome) {
            Result result = calc("8", null, WRITTEN_REQUIRED_ONLY, policy, false);

            assertThat(result.finalScore()).isEqualByComparingTo(expected);
            assertThat(result.outcome()).isEqualTo(outcome);
            assertThat(result.effectiveWrittenWeight()).isEqualByComparingTo(writtenWeight);
            assertThat(result.effectivePresentationWeight()).isEqualByComparingTo(presentationWeight);
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("Written part not delivered zeroes the work, whatever the policy")
        @CsvSource({ "FIXED_WEIGHT", "REDISTRIBUTE_TO_PRESENT" })
        void writtenMissingZeroes(MissingPartPolicy policy) {
            Result result = calc(null, "10", WRITTEN_REQUIRED_ONLY, policy, false);

            assertThat(result.finalScore()).isEqualByComparingTo("0");
            assertThat(result.outcome()).isEqualTo(Outcome.ZEROED_REQUIRED_MISSING);
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("Presentation graded 0 (done, not missing) is weighted, never redistributed")
        @CsvSource({ "FIXED_WEIGHT", "REDISTRIBUTE_TO_PRESENT" })
        void presentationZeroIsNotMissing(MissingPartPolicy policy) {
            // zeroCountsAsMissing only applies to required parts
            Result result = calc("8", "0", WRITTEN_REQUIRED_ONLY, policy, true);

            assertThat(result.finalScore()).isEqualByComparingTo("4.80");
            assertThat(result.outcome()).isEqualTo(Outcome.WEIGHTED);
        }

        @Test
        @DisplayName("Written part graded 0 zeroes the work only with zeroCountsAsMissing")
        void writtenZero() {
            assertThat(calc("0", "10", WRITTEN_REQUIRED_ONLY, FIXED_WEIGHT, false).finalScore())
                    .isEqualByComparingTo("4.00");
            assertThat(calc("0", "10", WRITTEN_REQUIRED_ONLY, FIXED_WEIGHT, true).outcome())
                    .isEqualTo(Outcome.ZEROED_REQUIRED_SCORE_ZERO);
        }

        @Test
        @DisplayName("Both parts done: weighted average")
        void bothDone() {
            Result result = calc("8", "6", WRITTEN_REQUIRED_ONLY, REDISTRIBUTE_TO_PRESENT, false);

            assertThat(result.finalScore()).isEqualByComparingTo("7.20");
            assertThat(result.outcome()).isEqualTo(Outcome.WEIGHTED);
        }

        @Test
        @DisplayName("Nothing done: the required written part is missing")
        void nothingDone() {
            assertThat(calc(null, null, WRITTEN_REQUIRED_ONLY, REDISTRIBUTE_TO_PRESENT, false).outcome())
                    .isEqualTo(Outcome.ZEROED_REQUIRED_MISSING);
        }
    }

    @Nested
    @DisplayName("PRESENTATION_REQUIRED_ONLY")
    class PresentationRequiredOnly {

        @ParameterizedTest(name = "{0}: written part missing -> {1}")
        @DisplayName("Written part not delivered follows the missing-part policy")
        @CsvSource(delimiter = ';', value = {
                "FIXED_WEIGHT; 3.60; 0.6; 0.4; OPTIONAL_MISSING_FIXED_WEIGHT",
                "REDISTRIBUTE_TO_PRESENT; 9.00; 0; 1; OPTIONAL_MISSING_REDISTRIBUTED" })
        void writtenMissing(MissingPartPolicy policy, String expected, String writtenWeight,
                            String presentationWeight, Outcome outcome) {
            Result result = calc(null, "9", PRESENTATION_REQUIRED_ONLY, policy, false);

            assertThat(result.finalScore()).isEqualByComparingTo(expected);
            assertThat(result.outcome()).isEqualTo(outcome);
            assertThat(result.effectiveWrittenWeight()).isEqualByComparingTo(writtenWeight);
            assertThat(result.effectivePresentationWeight()).isEqualByComparingTo(presentationWeight);
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("Presentation not done zeroes the work, whatever the policy")
        @CsvSource({ "FIXED_WEIGHT", "REDISTRIBUTE_TO_PRESENT" })
        void presentationMissingZeroes(MissingPartPolicy policy) {
            Result result = calc("10", null, PRESENTATION_REQUIRED_ONLY, policy, false);

            assertThat(result.finalScore()).isEqualByComparingTo("0");
            assertThat(result.outcome()).isEqualTo(Outcome.ZEROED_REQUIRED_MISSING);
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("Written part graded 0 (delivered, not missing) is weighted, never redistributed")
        @CsvSource({ "FIXED_WEIGHT", "REDISTRIBUTE_TO_PRESENT" })
        void writtenZeroIsNotMissing(MissingPartPolicy policy) {
            Result result = calc("0", "9", PRESENTATION_REQUIRED_ONLY, policy, true);

            assertThat(result.finalScore()).isEqualByComparingTo("3.60");
            assertThat(result.outcome()).isEqualTo(Outcome.WEIGHTED);
        }

        @Test
        @DisplayName("Presentation graded 0 zeroes the work only with zeroCountsAsMissing")
        void presentationZero() {
            assertThat(calc("10", "0", PRESENTATION_REQUIRED_ONLY, FIXED_WEIGHT, false).finalScore())
                    .isEqualByComparingTo("6.00");
            assertThat(calc("10", "0", PRESENTATION_REQUIRED_ONLY, FIXED_WEIGHT, true).outcome())
                    .isEqualTo(Outcome.ZEROED_REQUIRED_SCORE_ZERO);
        }

        @Test
        @DisplayName("Limits: only the presentation, at 10, redistributed -> 10")
        void maxScoreRedistributed() {
            assertThat(calc(null, "10", PRESENTATION_REQUIRED_ONLY, REDISTRIBUTE_TO_PRESENT, false).finalScore())
                    .isEqualByComparingTo("10.00");
        }
    }

    @Nested
    @DisplayName("Weights")
    class Weights {

        @Test
        @DisplayName("Weights not adding up to 1 are normalized (3 / 2 -> 0.6 / 0.4)")
        void normalized() {
            Result result = calc("8", "6", "3", "2", BOTH_REQUIRED, null, false);

            assertThat(result.finalScore()).isEqualByComparingTo("7.20");
            assertThat(result.effectiveWrittenWeight()).isEqualByComparingTo("0.6");
            assertThat(result.effectivePresentationWeight()).isEqualByComparingTo("0.4");
            assertThat(result.weightsNormalized()).isTrue();
        }

        @Test
        @DisplayName("Normalized weights also apply with FIXED_WEIGHT")
        void normalizedWithFixedWeight() {
            // 70 / 30 -> 0.7 / 0.3; presentation missing: 10 × 0.7
            assertThat(calc("10", null, "70", "30", WRITTEN_REQUIRED_ONLY, FIXED_WEIGHT, false).finalScore())
                    .isEqualByComparingTo("7.00");
        }

        @Test
        @DisplayName("Periodic weights (1/3, 2/3) keep full precision until the final half-up rounding")
        void precision() {
            // 9 × 1/3 + 6 × 2/3 = 7 (not 6.99); 8 × 1/3 + 7 × 2/3 = 7.333... -> 7.33; 8 × 1/3 + 8.5 × 2/3 = 8.333 -> 8.33
            assertThat(calc("9", "6", "1", "2", BOTH_REQUIRED, null, false).finalScore()).hasToString("7.00");
            assertThat(calc("8", "7", "1", "2", BOTH_REQUIRED, null, false).finalScore()).hasToString("7.33");
            // 7.25 × 0.5 + 7.26 × 0.5 = 7.255 -> 7.26 (half up)
            assertThat(calc("7.25", "7.26", "1", "1", BOTH_REQUIRED, null, false).finalScore()).hasToString("7.26");
            assertThat(calc("8", "7", "1", "2", BOTH_REQUIRED, null, false).effectiveWrittenWeight())
                    .hasToString("0.3333");
        }

        @Test
        @DisplayName("A weight of 0 is allowed: that part does not count")
        void zeroWeight() {
            assertThat(calc("8", "2", "1", "0", BOTH_REQUIRED, null, false).finalScore())
                    .isEqualByComparingTo("8.00");
        }

        @ParameterizedTest(name = "written {0}, presentation {1}")
        @DisplayName("Negative, missing or all-zero weights are rejected")
        @CsvSource(delimiter = ';', value = {
                "-0.1; 1.1; cannot be negative",
                "0.5; -0.5; cannot be negative",
                "0; 0; cannot both be 0",
                "; 1; writtenWeight is required",
                "1; ; presentationWeight is required" })
        void invalidWeights(String writtenWeight, String presentationWeight, String message) {
            assertThatThrownBy(() -> calc("8", "6", writtenWeight, presentationWeight, BOTH_REQUIRED, null, false))
                    .isInstanceOf(InvalidWorkGradeException.class)
                    .hasMessageContaining(message);
        }
    }

    @Nested
    @DisplayName("Invalid input")
    class InvalidInput {

        @ParameterizedTest(name = "written {0}, presentation {1}")
        @DisplayName("Scores outside 0 to 10 are rejected")
        @CsvSource(delimiter = ';', value = {
                "-0.01; 5; writtenScore",
                "10.01; 5; writtenScore",
                "5; -1; presentationScore",
                "5; 10.5; presentationScore" })
        void scoreOutOfRange(String written, String presentation, String field) {
            assertThatThrownBy(() -> calc(written, presentation, BOTH_REQUIRED, null, false))
                    .isInstanceOf(InvalidWorkGradeException.class)
                    .hasMessageContaining(field + " must be between 0 and 10");
        }

        @Test
        @DisplayName("Mode is required")
        void modeRequired() {
            assertThatThrownBy(() -> calc("8", "6", null, null, false))
                    .isInstanceOf(InvalidWorkGradeException.class)
                    .hasMessageContaining("requirementMode is required");
        }

        @ParameterizedTest(name = "{0}")
        @DisplayName("Missing-part policy is required when one part is optional")
        @CsvSource({ "WRITTEN_REQUIRED_ONLY", "PRESENTATION_REQUIRED_ONLY" })
        void policyRequired(WorkRequirementMode mode) {
            assertThatThrownBy(() -> calc("8", "6", mode, null, false))
                    .isInstanceOf(InvalidWorkGradeException.class)
                    .hasMessageContaining("missingPartPolicy is required for " + mode);
        }

        @Test
        @DisplayName("Missing-part policy is not accepted with BOTH_REQUIRED")
        void policyNotAcceptedWithBothRequired() {
            assertThatThrownBy(() -> calc("8", "6", BOTH_REQUIRED, FIXED_WEIGHT, false))
                    .isInstanceOf(InvalidWorkGradeException.class)
                    .hasMessageContaining("does not apply to BOTH_REQUIRED");
        }

        @Test
        @DisplayName("Validation also runs when a required part is missing (invalid input never yields a 0)")
        void validatesBeforeZeroing() {
            assertThatThrownBy(() -> calc(null, "11", BOTH_REQUIRED, null, false))
                    .isInstanceOf(InvalidWorkGradeException.class);
        }
    }
}
