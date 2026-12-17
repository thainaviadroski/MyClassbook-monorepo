package dev.thaina.myclassbook_api.dto.disciplines;

import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

// Grade distribution of one period; the list of a discipline uses a single periodType and covers all its periods
public record GradeDistributionRequest(
        @Schema(description = "The same for every period. SEMESTER duration: BIMONTHLY (periods 1-2); "
                + "ANNUAL duration: SEMESTER (1-2), TRIMESTER (1-3) or BIMONTHLY (1-4)")
        @NotNull PeriodType periodType,
        @Schema(description = "Period number, from 1 to the number of periods of periodType", example = "1")
        @NotNull @Min(1) @Max(4) Integer period,
        @Schema(description = "Maximum grade of the period", example = "10.00")
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal finalGrade,
        @Schema(description = "Exam weight: an EXAM score (0 to 10) is worth score × examGrade / 10", example = "6.00")
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal examGrade,
        @Schema(description = "Maximum points from academic works (ASSIGNMENT / PROJECT / PARTICIPATION)", example = "4.00")
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal academicWorksGrade
) {
}
