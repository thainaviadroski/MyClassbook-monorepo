package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Weighting rules of a grade in the student's final grade.
 * <ul>
 *   <li>EXAM: the stored grade is the score the student got on the exam (0 to 10); it is worth
 *       {@code score × examGrade / 10} in the final grade.</li>
 *   <li>Other types: the stored grade is already points and counts as is.
 *       RECOVERY keeps this behavior until its rule is defined.</li>
 * </ul>
 * Values returned here are not rounded; validations compare them as they are, and only responses
 * round them with {@link #round(BigDecimal)}.
 */
public final class GradeWeights {

    private static final int EXAM_SCALE_MAX = 10;

    private GradeWeights() {
    }

    // What the grade adds to the final grade
    public static BigDecimal weightedGrade(Grades grade) {
        if (grade.getType().isExam()) {
            return examValue(grade.getGrade(), grade.getDiscipline());
        }
        return grade.getGrade();
    }

    /**
     * Value of an exam score in the final grade: score × examGrade / 10.
     * A discipline without examGrade configured has no weight, so the score counts as is.
     * Dividing by 10 only moves the decimal point, so the result is exact.
     */
    public static BigDecimal examValue(BigDecimal score, Disciplines discipline) {
        BigDecimal examGrade = discipline.getExamGrade();
        if (examGrade == null) {
            return score;
        }
        return score.multiply(examGrade).movePointLeft(1);
    }

    /**
     * Highest exam score (0 to 10) whose value still fits in {@code remainingValue} points.
     * Rounded down so the score shown in the error message is always accepted.
     */
    public static BigDecimal maxExamScoreFor(BigDecimal remainingValue, Disciplines discipline) {
        BigDecimal examGrade = discipline.getExamGrade();
        BigDecimal remaining = remainingValue.max(BigDecimal.ZERO);
        BigDecimal maxScore = examGrade == null
                ? remaining
                : examGrade.signum() == 0
                    ? BigDecimal.valueOf(EXAM_SCALE_MAX)
                    : remaining.multiply(BigDecimal.TEN).divide(examGrade, 2, RoundingMode.DOWN);
        return maxScore.min(BigDecimal.valueOf(EXAM_SCALE_MAX)).setScale(2, RoundingMode.DOWN);
    }

    // Rounding applied to calculated values in responses: 1 decimal, any further digit rounds up (7.21 -> 7.3)
    public static BigDecimal round(BigDecimal value) {
        return value == null ? null : value.setScale(1, RoundingMode.UP);
    }
}
