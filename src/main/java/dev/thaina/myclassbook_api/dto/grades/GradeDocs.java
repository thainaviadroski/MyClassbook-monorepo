package dev.thaina.myclassbook_api.dto.grades;

// OpenAPI descriptions shared by the grade DTOs
final class GradeDocs {

    static final String GRADE = "For EXAM: score the student got on the exam, from 0 to 10 "
            + "(it is worth grade × the period's examGrade / 10 in the period grade). "
            + "RECOVERY: grade of the extra recovery period, at most the discipline's recoveryGrade. "
            + "Other types: points, added to the period grade as is.";

    static final String WEIGHTED_GRADE = "What this grade adds to the student's period grade, rounded up to 1 decimal. "
            + "EXAM: grade × the period's examGrade / 10; other types: equal to grade.";

    static final String PERIOD = "Period of the discipline's grade distribution (1 to its number of periods). "
            + "Required for every type except RECOVERY, which belongs to the extra recovery period and has none.";

    private GradeDocs() {
    }
}
