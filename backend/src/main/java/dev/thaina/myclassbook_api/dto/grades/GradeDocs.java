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

    static final String COMPOSITION = "Optional for academic works (ASSIGNMENT / PROJECT / PARTICIPATION): a work made of "
            + "a written part and a presentation. When sent, grade is not sent: it is calculated from the parts "
            + "(0 to 10, 2 decimals) and the formula, if any, is applied to it. On PATCH the whole object is replaced.";

    static final String WRITTEN_SCORE = "Score of the written part, 0 to 10; null (or omitted) when it was not "
            + "delivered, which is not the same as 0.";

    static final String PRESENTATION_SCORE = "Score of the presentation, 0 to 10; null (or omitted) when it was not "
            + "done, which is not the same as 0.";

    static final String PART_WEIGHT = "Weight of the part, not negative. Weights that do not add up to 1 are "
            + "normalized (each divided by their sum); they cannot both be 0.";

    static final String REQUIREMENT_MODE = "BOTH_REQUIRED: a missing part makes the work worth 0. "
            + "WRITTEN_REQUIRED_ONLY / PRESENTATION_REQUIRED_ONLY: a missing required part makes it worth 0; "
            + "a missing optional part follows missingPartPolicy.";

    static final String MISSING_PART_POLICY = "Required unless requirementMode is BOTH_REQUIRED (where it is not "
            + "accepted). FIXED_WEIGHT: the missing optional part counts as 0 with its weight. "
            + "REDISTRIBUTE_TO_PRESENT: the done part takes 100% of the weight.";

    static final String ZERO_COUNTS_AS_MISSING = "When true, a 0 in a required part zeroes the work as if the part "
            + "was not done. When false (default), 0 is just a low score.";

    static final String OUTCOME = "WEIGHTED, ZEROED_REQUIRED_MISSING, ZEROED_REQUIRED_SCORE_ZERO, "
            + "OPTIONAL_MISSING_FIXED_WEIGHT or OPTIONAL_MISSING_REDISTRIBUTED";

    private GradeDocs() {
    }
}
