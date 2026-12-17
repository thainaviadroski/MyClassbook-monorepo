package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.GradeType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GradesUpdateRequest(
        Long studentId,
        Long disciplineId,
        @Schema(description = GradeDocs.GRADE + " Not accepted for a work with a composition: change the composition "
                + "instead.", example = "8.00")
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal grade,
        @Schema(description = "Changing the type to RECOVERY clears the period; changing it to EXAM or RECOVERY "
                + "clears the formula and the composition")
        GradeType type,
        @Schema(description = GradeDocs.PERIOD, example = "1", nullable = true)
        @Min(1) @Max(4) Integer period,
        @Schema(description = GradeDocs.FORMULA + " Send an empty string to remove it.", example = "grade / 10 * 2",
                nullable = true)
        @Size(max = 200) String formula,
        @Size(min = 1, max = 100) String description,
        @Schema(description = GradeDocs.COMPOSITION + " A work given a composition has its grade recalculated.",
                nullable = true)
        @Valid GradeCompositionRequest composition
) {
}
