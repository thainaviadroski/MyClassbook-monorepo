package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.GradeType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GradesUpdateRequest(
        Long studentId,
        Long disciplineId,
        @Schema(description = GradeDocs.GRADE, example = "8.00")
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal grade,
        GradeType type,
        @Size(min = 1, max = 100) String description
) {
}
