package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.GradeType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GradesCreateRequest(
        @NotNull Long studentId,
        @NotNull Long disciplineId,
        @Schema(description = GradeDocs.GRADE + " Required unless composition is sent.", example = "8.00",
                nullable = true)
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal grade,
        @NotNull GradeType type,
        @Schema(description = GradeDocs.PERIOD, example = "1", nullable = true)
        @Min(1) @Max(4) Integer period,
        @Schema(description = GradeDocs.FORMULA, example = "grade / 10 * 2", nullable = true)
        @Size(max = 200) String formula,
        @Size(max = 100) String description,
        @Schema(description = GradeDocs.COMPOSITION, nullable = true)
        @Valid GradeCompositionRequest composition
) {
}
