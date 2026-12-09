package dev.thaina.myclassbook_api.support;

import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.entities.enums.PeriodType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

public final class GradeFixtures {

    public static final long DISCIPLINE_ID = 1L;
    public static final long STUDENT_ID = 2L;
    public static final String RECOVERY_GRADE = "10";

    private GradeFixtures() {
    }

    public static BigDecimal bd(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    public static Students student() {
        return Students.builder().id(STUDENT_ID).name("Ana").build();
    }

    // SEMESTER discipline (periods 1 and 2) with the same distribution in both periods
    public static Disciplines discipline(String examGrade, String academicWorksGrade, String finalGrade) {
        return discipline(PeriodType.SEMESTER, examGrade, academicWorksGrade, finalGrade);
    }

    // ANNUAL discipline with every period of the type sharing the given distribution
    public static Disciplines discipline(PeriodType type, String examGrade, String academicWorksGrade,
                                         String finalGrade) {
        Courses course = Courses.builder().id(5L).course("Computer Science").build();
        int periods = DisciplineDuration.ANNUAL.periodsOf(type).orElseThrow();
        List<GradeDistributions> distributions = new ArrayList<>(IntStream.rangeClosed(1, periods)
                .mapToObj(period -> GradeDistributions.builder()
                        .id(100L + period)
                        .periodType(type)
                        .period(period)
                        .examGrade(bd(examGrade))
                        .academicWorksGrade(bd(academicWorksGrade))
                        .finalGrade(bd(finalGrade))
                        .build())
                .toList());
        return Disciplines.builder()
                .id(DISCIPLINE_ID)
                .discipline("Algorithms")
                .course(course)
                .duration(DisciplineDuration.ANNUAL)
                .recoveryGrade(bd(RECOVERY_GRADE))
                .gradeDistributions(distributions)
                .students(new HashSet<>(Set.of(student())))
                .build();
    }

    // Grade in period 1 (RECOVERY has no period)
    public static Grades grade(long id, Students student, Disciplines discipline, GradeType type, String value) {
        return grade(id, student, discipline, type, value, type.isRecovery() ? null : 1);
    }

    public static Grades grade(long id, Students student, Disciplines discipline, GradeType type, String value,
                               Integer period) {
        return Grades.builder()
                .id(id)
                .student(student)
                .discipline(discipline)
                .type(type)
                .period(period)
                .grade(bd(value))
                .build();
    }
}
