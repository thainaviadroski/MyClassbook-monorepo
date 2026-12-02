package dev.thaina.myclassbook_api.dto.grades;

// OpenAPI descriptions shared by the grade DTOs
final class GradeDocs {

    static final String GRADE = "For EXAM: score the student got on the exam, from 0 to 10 "
            + "(it is worth grade × discipline examGrade / 10 in the final grade). "
            + "Other types: points, added to the final grade as is.";

    static final String WEIGHTED_GRADE = "What this grade adds to the student's final grade, rounded up to 1 decimal. "
            + "EXAM: grade × discipline examGrade / 10; other types: equal to grade.";

    private GradeDocs() {
    }
}
