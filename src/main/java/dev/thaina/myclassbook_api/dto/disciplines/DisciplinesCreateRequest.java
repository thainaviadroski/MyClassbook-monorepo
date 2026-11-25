package dev.thaina.myclassbook_api.dto.disciplines;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DisciplinesCreateRequest(
        @NotBlank @Size(max = 255) String discipline,
        @NotNull Long courseId,
        @NotBlank @Size(max = 10) String codClass,
        @NotBlank
        @Pattern(regexp = "^\\d{4}/[12]$", message = "academicTerm must follow the format YYYY/S (e.g. 2026/2)")
        String academicTerm
) {
}
