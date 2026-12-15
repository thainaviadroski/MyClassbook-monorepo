package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;

class FinalGradeCalculatorTest {

    private final Students student = student();

    @Test
    @DisplayName("Final grade is the average of the period totals when no recovery is needed")
    void averageOfThePeriodsWithoutRecovery() {
        Disciplines discipline = discipline("6", "4", "10");
        // Period 1: 8 × 6 / 10 + 3 = 7.8; period 2: 10 × 6 / 10 + 2 = 8.0
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.EXAM, "8", 1),
                grade(2, student, discipline, GradeType.ASSIGNMENT, "3", 1),
                grade(3, student, discipline, GradeType.EXAM, "10", 2),
                grade(4, student, discipline, GradeType.PROJECT, "2", 2)));

        assertThat(result.periods()).extracting(FinalGradeCalculator.PeriodResult::total)
                .usingElementComparator(java.math.BigDecimal::compareTo)
                .containsExactly(bd("7.8"), bd("8.0"));
        assertThat(result.average()).isEqualByComparingTo("7.9");
        assertThat(result.recoveryRequired()).isFalse();
        assertThat(result.finalGrade()).isEqualByComparingTo("7.9");
    }

    @Test
    @DisplayName("Academic works enter the period grade through their formula; works without formula count as is")
    void worksUseTheirFormulaInThePeriodGrade() {
        Disciplines discipline = discipline("6", "4", "10");
        Grades assignment = grade(2, student, discipline, GradeType.ASSIGNMENT, "10", 1);
        assignment.setFormula("grade / 10 * 2");
        // Period 1: exam 8 × 6 / 10 = 4.8; works 2 (formula) + 1 (as is) = 3; total 7.8
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.EXAM, "8", 1),
                assignment,
                grade(3, student, discipline, GradeType.PARTICIPATION, "1", 1)));

        FinalGradeCalculator.PeriodResult period1 = result.periods().getFirst();
        assertThat(period1.works()).isEqualByComparingTo("3");
        assertThat(period1.total()).isEqualByComparingTo("7.8");
    }

    @Test
    @DisplayName("A period without grades counts as zero in the average")
    void periodWithoutGradesCountsAsZero() {
        Disciplines discipline = discipline(PeriodType.TRIMESTER, "6", "4", "10");
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.EXAM, "10", 1),
                grade(2, student, discipline, GradeType.ASSIGNMENT, "4", 1)));

        assertThat(result.periods()).hasSize(3);
        assertThat(result.periods().get(1).examScore()).isNull();
        // (10 + 0 + 0) / 3
        assertThat(GradeWeights.round(result.average())).hasToString("3.4");
        assertThat(result.recoveryRequired()).isTrue();
    }

    @Test
    @DisplayName("Recovery is averaged with the periods average when it is below 7")
    void recoveryIsAveragedWithThePeriodsWhenBelowSeven() {
        Disciplines discipline = discipline("6", "4", "10");
        // Period 1: 5 × 6 / 10 + 2 = 5.0; period 2: 6.0; average 5.5; recovery 9 -> (5.5 + 9) / 2 = 7.25
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.EXAM, "5", 1),
                grade(2, student, discipline, GradeType.ASSIGNMENT, "2", 1),
                grade(3, student, discipline, GradeType.EXAM, "10", 2),
                grade(4, student, discipline, GradeType.RECOVERY, "9")));

        assertThat(result.average()).isEqualByComparingTo("5.5");
        assertThat(result.recoveryRequired()).isTrue();
        assertThat(result.recovery()).isEqualByComparingTo("9");
        assertThat(result.finalGrade()).isEqualByComparingTo("7.25");
        assertThat(GradeWeights.round(result.finalGrade())).hasToString("7.3");
    }

    @Test
    @DisplayName("Recovery value is capped at the discipline recovery grade")
    void recoveryIsCappedAtTheDisciplineRecoveryGrade() {
        Disciplines discipline = discipline("6", "4", "10");
        discipline.setRecoveryGrade(bd("7"));
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.RECOVERY, "9")));

        assertThat(result.recovery()).isEqualByComparingTo("7");
        // (0 + 7) / 2
        assertThat(result.finalGrade()).isEqualByComparingTo("3.5");
    }

    @Test
    @DisplayName("Recovery is ignored when the periods average reaches 7")
    void recoveryIsIgnoredWhenTheAverageReachesSeven() {
        Disciplines discipline = discipline("6", "4", "10");
        FinalGradeCalculator.Result result = FinalGradeCalculator.calculate(discipline, List.of(
                grade(1, student, discipline, GradeType.EXAM, "10", 1),
                grade(2, student, discipline, GradeType.ASSIGNMENT, "2", 1),
                grade(3, student, discipline, GradeType.EXAM, "10", 2),
                grade(4, student, discipline, GradeType.ASSIGNMENT, "0", 2),
                grade(5, student, discipline, GradeType.RECOVERY, "2")));

        // (8 + 6) / 2 = 7
        assertThat(result.average()).isEqualByComparingTo("7");
        assertThat(result.recoveryRequired()).isFalse();
        assertThat(result.finalGrade()).isEqualByComparingTo("7");
    }

    @Test
    @DisplayName("Passing (>= 7) is decided on the rounded average")
    void passingIsDecidedOnTheRoundedAverage() {
        assertThat(FinalGradeCalculator.isBelowPassing(bd("6.91"))).isFalse(); // shown as 7.0
        assertThat(FinalGradeCalculator.isBelowPassing(bd("6.9"))).isTrue();
    }
}
