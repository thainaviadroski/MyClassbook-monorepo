package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

class GradeWeightsTest {

    @Test
    @DisplayName("Exam weighted grade = score x period exam grade / 10")
    void examIsWorthScoreTimesThePeriodExamGradeOverTen() {
        Disciplines discipline = discipline("6", "4", "10");
        discipline.distributionFor(2).orElseThrow().setExamGrade(bd("5"));

        assertThat(GradeWeights.weightedGrade(grade(1, student(), discipline, GradeType.EXAM, "8", 1)))
                .isEqualByComparingTo("4.8");
        assertThat(GradeWeights.weightedGrade(grade(2, student(), discipline, GradeType.EXAM, "8", 2)))
                .isEqualByComparingTo("4.0");
    }

    @Test
    @DisplayName("Exam value keeps full precision; rounding (up, 1 decimal) only happens for the response")
    void examValueIsNotRoundedUntilTheResponse() {
        Disciplines discipline = discipline("6.5", "3.5", "10");
        // 7.33 × 6.5 / 10 = 4.7645
        assertThat(GradeWeights.examValue(bd("7.33"), discipline.distributionFor(1).orElseThrow()))
                .isEqualByComparingTo("4.7645");
        assertThat(GradeWeights.round(bd("4.7645"))).hasToString("4.8");
        assertThat(GradeWeights.round(bd("4.71"))).hasToString("4.8");
        assertThat(GradeWeights.round(bd("4.70"))).hasToString("4.7");
        assertThat(GradeWeights.round(bd("4.75"))).hasToString("4.8");
    }

    @Test
    @DisplayName("Non-exam grade types count with their raw value")
    void otherTypesCountAsIs() {
        Disciplines discipline = discipline("6", "4", "10");
        assertThat(GradeWeights.weightedGrade(grade(1, student(), discipline, GradeType.ASSIGNMENT, "3")))
                .isEqualByComparingTo("3");
        assertThat(GradeWeights.weightedGrade(grade(2, student(), discipline, GradeType.RECOVERY, "6")))
                .isEqualByComparingTo("6");
    }
}
