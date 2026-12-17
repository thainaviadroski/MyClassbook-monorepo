package dev.thaina.myclassbook_api.dto.disciplines;

import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record DisciplinesCreateRequest(
        @NotBlank @Size(max = 255) String discipline,
        @NotNull Long courseId,
        @NotBlank @Size(max = 10) String codClass,
        @NotBlank
        @Pattern(regexp = "^\\d{4}/[12]$", message = "academicTerm must follow the format YYYY/S (e.g. 2026/2)")
        String academicTerm,
        @Schema(description = "SEMESTER: 2 BIMONTHLY periods; ANNUAL: 2 SEMESTER, 3 TRIMESTER or 4 BIMONTHLY periods")
        @NotNull DisciplineDuration duration,
        @Schema(description = "Maximum grade of the extra recovery period, taken when the average is below 7",
                example = "10.00")
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal recoveryGrade,
        @Schema(description = "Grade distribution of each period: one periodType allowed by the duration, periods 1 "
                + "to its number of periods. When omitted, the duration's default is used: BIMONTHLY periods with "
                + "finalGrade 10, examGrade 6 and academicWorksGrade 4")
        @Size(min = 1, max = 4) List<@NotNull @Valid GradeDistributionRequest> gradeDistributions
) {
}
