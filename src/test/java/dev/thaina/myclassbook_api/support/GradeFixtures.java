package dev.thaina.myclassbook_api.support;

import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

public final class GradeFixtures {

    public static final long DISCIPLINE_ID = 1L;
    public static final long STUDENT_ID = 2L;

    private GradeFixtures() {
    }

    public static BigDecimal bd(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    public static Students student() {
        return Students.builder().id(STUDENT_ID).name("Ana").build();
    }

    // Discipline with the given distribution; null leaves a limit not configured
    public static Disciplines discipline(String examGrade, String academicWorksGrade, String finalGrade) {
        Courses course = Courses.builder().id(5L).course("Computer Science").build();
        return Disciplines.builder()
                .id(DISCIPLINE_ID)
                .discipline("Algorithms")
                .course(course)
                .examGrade(bd(examGrade))
                .academicWorksGrade(bd(academicWorksGrade))
                .finalGrade(bd(finalGrade))
                .students(new HashSet<>(Set.of(student())))
                .build();
    }

    public static Grades grade(long id, Students student, Disciplines discipline, GradeType type, String value) {
        return Grades.builder()
                .id(id)
                .student(student)
                .discipline(discipline)
                .type(type)
                .grade(bd(value))
                .build();
    }
}
