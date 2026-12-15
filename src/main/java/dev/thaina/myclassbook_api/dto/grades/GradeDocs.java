package dev.thaina.myclassbook_api.dto.grades;

// OpenAPI descriptions shared by the grade DTOs
final class GradeDocs {

    static final String GRADE = "For EXAM: score the student got on the exam, from 0 to 10 "
            + "(it is worth grade × the period's examGrade / 10 in the period grade). "
            + "RECOVERY: grade of the extra recovery period, at most the discipline's recoveryGrade. "
            + "ASSIGNMENT / PROJECT / PARTICIPATION: points added to the period grade as is, or the value the "
            + "formula turns into points when the grade has one.";

    static final String WEIGHTED_GRADE = "What this grade adds to the student's period grade, rounded up to 1 decimal. "
            + "EXAM: grade × the period's examGrade / 10; academic works with a formula: the formula's result; "
            + "other types: equal to grade.";

    static final String FORMULA = "Optional custom formula of an academic work (ASSIGNMENT / PROJECT / PARTICIPATION) "
            + "that turns grade into the points the work adds to the period. Variables: grade (value entered), "
            + "academicWorksGrade, examGrade and finalGrade (limits of the grade's period). Operators + - * / and "
            + "parentheses; functions min(a, b, ...) and max(a, b, ...). The period's academic works points cannot "
            + "exceed academicWorksGrade. Without a formula the grade counts as is.";

    static final String PERIOD = "Period of the discipline's grade distribution (1 to its number of periods). "
            + "Required for every type except RECOVERY, which belongs to the extra recovery period and has none.";

    private GradeDocs() {
    }
}
