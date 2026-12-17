package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

// Grade of a student in one period, calculated with that period's grade distribution
public record PeriodFinalGradeResponse(
        PeriodType periodType,
        Integer period,
        @Schema(description = "Score the student got on the period exam (0 to 10), or null when it was not given yet",
                example = "8.0", nullable = true)
        BigDecimal examScore,
        @Schema(description = "Value of the exam in the period grade: examScore × maxExamGrade / 10", example = "4.8")
        BigDecimal examGrade,
        @Schema(description = "Exam weight of the period", example = "6.00")
        BigDecimal maxExamGrade,
        @Schema(description = "Points of the ASSIGNMENT / PROJECT / PARTICIPATION grades of the period "
                + "(each one through its formula, when it has one)", example = "3.0")
        BigDecimal academicWorksGrade,
        @Schema(description = "Academic works weight of the period", example = "4.00")
        BigDecimal maxAcademicWorksGrade,
        @Schema(description = "examGrade + academicWorksGrade", example = "7.8")
        BigDecimal finalGrade,
        @Schema(description = "Maximum grade of the period", example = "10.00")
        BigDecimal maxFinalGrade
) {
}
