package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import org.junit.jupiter.api.Test;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

class GradeWeightsTest {

    @Test
    void examIsWorthScoreTimesExamGradeOverTen() {
        Disciplines discipline = discipline("6", "4", "10");
        assertThat(GradeWeights.weightedGrade(grade(1, student(), discipline, GradeType.EXAM, "8")))
                .isEqualByComparingTo("4.8");
    }

    @Test
    void examValueIsNotRoundedUntilTheResponse() {
        Disciplines discipline = discipline("6.5", "3.5", "10");
        // 7.33 × 6.5 / 10 = 4.7645
        assertThat(GradeWeights.examValue(bd("7.33"), discipline)).isEqualByComparingTo("4.7645");
        assertThat(GradeWeights.round(bd("4.7645"))).hasToString("4.8");
        assertThat(GradeWeights.round(bd("4.71"))).hasToString("4.8");
        assertThat(GradeWeights.round(bd("4.70"))).hasToString("4.7");
        assertThat(GradeWeights.round(bd("4.75"))).hasToString("4.8");
    }

    @Test
    void otherTypesCountAsIs() {
        Disciplines discipline = discipline("6", "4", "10");
        assertThat(GradeWeights.weightedGrade(grade(1, student(), discipline, GradeType.ASSIGNMENT, "3")))
                .isEqualByComparingTo("3");
    }

    @Test
    void maxExamScoreIsRoundedDownAndCappedAtTen() {
        Disciplines discipline = discipline("6", null, "10");
        // (10 − 5) × 10 / 6 = 8.333…
        assertThat(GradeWeights.maxExamScoreFor(bd("5"), discipline)).hasToString("8.33");
        assertThat(GradeWeights.maxExamScoreFor(bd("9"), discipline)).hasToString("10.00");
        assertThat(GradeWeights.maxExamScoreFor(bd("-1"), discipline)).hasToString("0.00");
    }
}
