package dev.thaina.myclassbook_api.dto.grades;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Final grade of a student in a discipline, calculated from the student's grades
 * and the discipline's grade distribution (examGrade, academicWorksGrade, finalGrade).
 */
public record StudentFinalGradeResponse(
        Long studentId,
        String studentName,
        Long disciplineId,
        String discipline,
        @Schema(description = "Score the student got on the exam (0 to 10), or null when it was not given yet",
                example = "8.00", nullable = true)
        BigDecimal examScore,
        @Schema(description = "Value of the exam in the final grade: examScore × maxExamGrade / 10 "
                + "(a higher RECOVERY grade replaces it)", example = "4.80")
        BigDecimal examGrade,
        @Schema(description = "Exam weight of the discipline", example = "6.00")
        BigDecimal maxExamGrade,
        @Schema(description = "Sum of ASSIGNMENT / PROJECT / PARTICIPATION grades", example = "3.00")
        BigDecimal academicWorksGrade,
        @Schema(description = "Academic works weight of the discipline", example = "4.00")
        BigDecimal maxAcademicWorksGrade,
        @Schema(description = "examGrade + academicWorksGrade", example = "7.80")
        BigDecimal finalGrade,
        @Schema(description = "Maximum final grade of the discipline", example = "10.00")
        BigDecimal maxFinalGrade
) {
}
