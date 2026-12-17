package dev.thaina.myclassbook_api.dto.disciplines;

import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record DisciplinesUpdateRequest(
        @Size(min = 1, max = 255) String discipline,
        Long courseId,
        @Size(min = 1, max = 10) String codClass,
        @Pattern(regexp = "^\\d{4}/[12]$", message = "academicTerm must follow the format YYYY/S (e.g. 2026/2)")
        String academicTerm,
        @Schema(description = "New duration; the distribution (the one sent, or else the current one) must fit it")
        DisciplineDuration duration,
        @Schema(description = "Maximum grade of the extra recovery period, taken when the average is below 7")
        @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal recoveryGrade,
        @Schema(description = "When sent, replaces the whole distribution (periods are matched by number); "
                + "a period that has grades cannot be removed")
        @Size(min = 1, max = 4) List<@NotNull @Valid GradeDistributionRequest> gradeDistributions
) {
}
