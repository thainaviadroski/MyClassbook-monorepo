package dev.thaina.myclassbook_api.dto.disciplines;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DisciplinesCreateRequest(
        @NotBlank @Size(max = 255) String discipline,
        @NotNull Long courseId,
        @NotBlank @Size(max = 10) String codClass,
        @NotBlank
        @Pattern(regexp = "^\\d{4}/[12]$", message = "academicTerm must follow the format YYYY/S (e.g. 2026/2)")
        String academicTerm,
        // Maximum final grade of the discipline
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal finalGrade,
        // Maximum points from exams (EXAM / RECOVERY)
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal examGrade,
        // Maximum points from academic works (ASSIGNMENT / PROJECT / PARTICIPATION)
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal academicWorksGrade
) {
}
