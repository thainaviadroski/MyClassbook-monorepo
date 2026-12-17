package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy;
import dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = GradeDocs.COMPOSITION)
public record GradeCompositionRequest(
        @Schema(description = GradeDocs.WRITTEN_SCORE, example = "8.00", nullable = true)
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal writtenScore,
        @Schema(description = GradeDocs.PRESENTATION_SCORE, example = "6.50", nullable = true)
        @DecimalMin("0.0") @DecimalMax("10.0") @Digits(integer = 2, fraction = 2) BigDecimal presentationScore,
        @Schema(description = GradeDocs.PART_WEIGHT, example = "0.6")
        @NotNull @DecimalMin("0.0") @Digits(integer = 2, fraction = 4) BigDecimal writtenWeight,
        @Schema(description = GradeDocs.PART_WEIGHT, example = "0.4")
        @NotNull @DecimalMin("0.0") @Digits(integer = 2, fraction = 4) BigDecimal presentationWeight,
        @Schema(description = GradeDocs.REQUIREMENT_MODE)
        @NotNull WorkRequirementMode requirementMode,
        @Schema(description = GradeDocs.MISSING_PART_POLICY, nullable = true)
        MissingPartPolicy missingPartPolicy,
        @Schema(description = GradeDocs.ZERO_COUNTS_AS_MISSING, defaultValue = "false", nullable = true)
        Boolean zeroCountsAsMissing
) {
}
