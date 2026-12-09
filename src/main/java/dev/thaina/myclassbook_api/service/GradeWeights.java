package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Weighting rules of a grade in the student's period grade.
 * <ul>
 *   <li>EXAM: the stored grade is the score the student got on the exam (0 to 10); it is worth
 *       {@code score × examGrade / 10}, examGrade being the one of the grade's period.</li>
 *   <li>Other types: the stored grade is already points and counts as is (RECOVERY counts in the
 *       extra recovery period, see {@link FinalGradeCalculator}).</li>
 * </ul>
 * Values returned here are not rounded; validations compare them as they are, and only responses
 * round them with {@link #round(BigDecimal)}.
 */
public final class GradeWeights {

    private GradeWeights() {
    }

    // What the grade adds to the period grade
    public static BigDecimal weightedGrade(Grades grade) {
        if (grade.getType().isExam()) {
            return grade.getDiscipline().distributionFor(grade.getPeriod())
                    .map(distribution -> examValue(grade.getGrade(), distribution))
                    .orElse(grade.getGrade());
        }
        return grade.getGrade();
    }

    /**
     * Value of an exam score in the period grade: score × examGrade / 10.
     * Dividing by 10 only moves the decimal point, so the result is exact.
     */
    public static BigDecimal examValue(BigDecimal score, GradeDistributions distribution) {
        return score.multiply(distribution.getExamGrade()).movePointLeft(1);
    }

    // Rounding applied to calculated values in responses: 1 decimal, any further digit rounds up (7.21 -> 7.3)
    public static BigDecimal round(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.UP);
    }
}
