package dev.thaina.myclassbook_api.dto.grades;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Final grade of a student in a discipline: the average of the period grades and, when it is below 7,
 * the extra recovery period.
 */
public record StudentFinalGradeResponse(
        Long studentId,
        String studentName,
        Long disciplineId,
        String discipline,
        @Schema(description = "Grade of each period of the discipline's distribution")
        List<PeriodFinalGradeResponse> periods,
        @Schema(description = "Average of the period grades (a period without grades counts as 0)", example = "6.5")
        BigDecimal average,
        @Schema(description = "Whether the average is below 7, so the extra recovery period applies")
        boolean recoveryRequired,
        @Schema(description = "RECOVERY grade of the student (at most maxRecoveryGrade), or null when not given",
                example = "8.0", nullable = true)
        BigDecimal recoveryGrade,
        @Schema(description = "Maximum grade of the extra recovery period", example = "10.00")
        BigDecimal maxRecoveryGrade,
        @Schema(description = "average, or (average + recoveryGrade) / 2 when the recovery applies and was given",
                example = "7.3")
        BigDecimal finalGrade
) {
}
