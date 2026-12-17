package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.GradeType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record GradesResponse(
        Long id,
        Long studentId,
        String studentName,
        Long disciplineId,
        String discipline,
        @Schema(description = GradeDocs.PERIOD, example = "1", nullable = true)
        Integer period,
        @Schema(description = GradeDocs.GRADE, example = "8.00")
        BigDecimal grade,
        @Schema(description = GradeDocs.WEIGHTED_GRADE, example = "4.8")
        BigDecimal weightedGrade,
        GradeType type,
        @Schema(description = GradeDocs.FORMULA, example = "grade / 10 * 2", nullable = true)
        String formula,
        @Schema(description = "Written part + presentation of the work and how grade was calculated from them; "
                + "null for a grade without composition", nullable = true)
        GradeCompositionResponse composition,
        String description,
        LocalDateTime created
) {
}
