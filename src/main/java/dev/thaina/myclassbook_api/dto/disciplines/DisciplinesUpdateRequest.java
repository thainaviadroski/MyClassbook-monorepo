package dev.thaina.myclassbook_api.dto.disciplines;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DisciplinesUpdateRequest(
        @Size(min = 1, max = 255) String discipline,
        Long courseId,
        @Size(min = 1, max = 10) String codClass,
        @Pattern(regexp = "^\\d{4}/[12]$", message = "academicTerm must follow the format YYYY/S (e.g. 2026/2)")
        String academicTerm
) {
}
