package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Weighting rules of a grade in the student's period grade.
 * <ul>
 *   <li>EXAM: the stored grade is the score the student got on the exam (0 to 10); it is worth
 *       {@code score × examGrade / 10}, examGrade being the one of the grade's period.</li>
 *   <li>ASSIGNMENT / PROJECT / PARTICIPATION: the result of the grade's custom formula (see {@link GradeFormula}),
 *       evaluated with the limits of the grade's period; without a formula the grade counts as is.</li>
 *   <li>RECOVERY: the stored grade counts as is in the extra recovery period (see {@link FinalGradeCalculator}).</li>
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
        if (grade.getType().isAcademicWork() && grade.getFormula() != null) {
            return grade.getDiscipline().distributionFor(grade.getPeriod())
                    .map(distribution -> academicWorkValue(grade, distribution))
                    .orElse(grade.getGrade());
        }
        return grade.getGrade();
    }

    /**
     * Points an academic work adds to the period of the given distribution: its formula evaluated with that
     * distribution's limits, or the grade as is when it has no formula. Taking the distribution as a parameter
     * lets a new distribution be checked before it replaces the current one.
     *
     * @throws GradeFormula.InvalidFormulaException when the formula cannot be evaluated (division by zero)
     */
    public static BigDecimal academicWorkValue(Grades grade, GradeDistributions distribution) {
        if (grade.getFormula() == null) {
            return grade.getGrade();
        }
        try {
            return GradeFormula.parse(grade.getFormula()).evaluate(Map.of(
                    GradeFormula.GRADE, grade.getGrade(),
                    GradeFormula.ACADEMIC_WORKS_GRADE, distribution.getAcademicWorksGrade(),
                    GradeFormula.EXAM_GRADE, distribution.getExamGrade(),
                    GradeFormula.FINAL_GRADE, distribution.getFinalGrade()));
        } catch (GradeFormula.InvalidFormulaException e) {
            String gradeRef = grade.getId() != null ? "grade " + grade.getId() : "the grade";
            throw new GradeFormula.InvalidFormulaException("Formula '" + grade.getFormula() + "' of " + gradeRef
                    + " cannot be used in period " + distribution.getPeriod() + ": " + e.getMessage());
        }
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
