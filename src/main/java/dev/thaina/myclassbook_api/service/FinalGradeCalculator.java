package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.enums.GradeType;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Final grade of a student in a discipline:
 * <ol>
 *   <li>each period of the distribution: exam part (score × examGrade / 10) + academic works part (each work
 *       through its custom formula, when it has one; see {@link GradeWeights#academicWorkValue});</li>
 *   <li>average of the period grades; a period without grades counts as 0;</li>
 *   <li>average below {@link #PASSING_AVERAGE} (compared after rounding, as shown in responses): the extra
 *       recovery period applies, and when the student has a RECOVERY grade (at most the discipline's
 *       recoveryGrade) the final grade is (average + recovery) / 2.</li>
 * </ol>
 * Values are not rounded; responses round them with {@link GradeWeights#round(BigDecimal)}.
 */
public final class FinalGradeCalculator {

    public static final BigDecimal PASSING_AVERAGE = new BigDecimal("7");

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private FinalGradeCalculator() {
    }

    /**
     * @param examScore null when the period has no EXAM grade yet
     */
    public record PeriodResult(GradeDistributions distribution, BigDecimal examScore, BigDecimal exam,
                               BigDecimal works, BigDecimal total) {
    }

    /**
     * @param recovery the student's RECOVERY grade capped at the discipline's recoveryGrade; null when not given
     */
    public record Result(List<PeriodResult> periods, BigDecimal average, boolean recoveryRequired,
                         BigDecimal recovery, BigDecimal finalGrade) {
    }

    // grades: the student's grades in the discipline
    public static Result calculate(Disciplines discipline, List<Grades> grades) {
        List<PeriodResult> periods = discipline.getGradeDistributions().stream()
                .map(distribution -> period(distribution, grades.stream()
                        .filter(g -> !g.getType().isRecovery())
                        .filter(g -> Objects.equals(g.getPeriod(), distribution.getPeriod()))
                        .toList()))
                .toList();

        BigDecimal average = periods.isEmpty()
                ? BigDecimal.ZERO
                : periods.stream().map(PeriodResult::total).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(periods.size()), MathContext.DECIMAL64);
        boolean recoveryRequired = isBelowPassing(average);

        // Only one RECOVERY per student is accepted; the highest is taken if older data has more
        BigDecimal recovery = grades.stream()
                .filter(g -> g.getType().isRecovery())
                .map(Grades::getGrade)
                .max(Comparator.naturalOrder())
                .map(value -> cap(value, discipline.getRecoveryGrade()))
                .orElse(null);

        BigDecimal finalGrade = recoveryRequired && recovery != null
                ? average.add(recovery).divide(TWO, MathContext.DECIMAL64)
                : average;
        return new Result(periods, average, recoveryRequired, recovery, finalGrade);
    }

    // Uses the value shown in responses, so a 6.95 average shown as 7.0 does not require recovery
    public static boolean isBelowPassing(BigDecimal average) {
        return GradeWeights.round(average).compareTo(PASSING_AVERAGE) < 0;
    }

    private static PeriodResult period(GradeDistributions distribution, List<Grades> grades) {
        boolean hasExam = grades.stream().anyMatch(g -> g.getType().isExam());
        BigDecimal examScore = sumOf(grades, GradeType.EXAM_TYPES);

        // The caps never apply to grades validated by GradesService; they keep the result inside the
        // distribution for older data whose limits were filled in by the V13 migration
        BigDecimal exam = cap(GradeWeights.examValue(examScore, distribution), distribution.getExamGrade());
        BigDecimal works = cap(worksOf(grades, distribution), distribution.getAcademicWorksGrade());
        BigDecimal total = cap(exam.add(works), distribution.getFinalGrade());
        return new PeriodResult(distribution, hasExam ? examScore : null, exam, works, total);
    }

    private static BigDecimal sumOf(List<Grades> grades, Set<GradeType> types) {
        return grades.stream()
                .filter(g -> types.contains(g.getType()))
                .map(Grades::getGrade)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Points of the academic works of the period: each one through its custom formula, when it has one
    public static BigDecimal worksOf(List<Grades> grades, GradeDistributions distribution) {
        return grades.stream()
                .filter(g -> g.getType().isAcademicWork())
                .map(g -> GradeWeights.academicWorkValue(g, distribution))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal cap(BigDecimal value, BigDecimal limit) {
        return limit == null ? value : value.min(limit);
    }
}
