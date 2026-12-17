package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy;
import dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Written part + presentation of the work and how its grade was calculated")
public record GradeCompositionResponse(
        @Schema(nullable = true) BigDecimal writtenScore,
        @Schema(nullable = true) BigDecimal presentationScore,
        BigDecimal writtenWeight,
        BigDecimal presentationWeight,
        WorkRequirementMode requirementMode,
        @Schema(nullable = true) MissingPartPolicy missingPartPolicy,
        boolean zeroCountsAsMissing,
        @Schema(description = GradeDocs.OUTCOME)
        WorkGradeCalculator.Outcome outcome,
        @Schema(description = "Weight the written part actually had (after normalization and redistribution)")
        BigDecimal effectiveWrittenWeight,
        @Schema(description = "Weight the presentation actually had (after normalization and redistribution)")
        BigDecimal effectivePresentationWeight,
        @Schema(description = "Whether the weights given did not add up to 1 and were normalized")
        boolean weightsNormalized,
        @Schema(description = "Readable explanation of the outcome")
        String reason
) {
}
