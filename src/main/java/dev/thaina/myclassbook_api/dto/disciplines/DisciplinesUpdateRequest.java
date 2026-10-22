package dev.thaina.myclassbook_api.dto.disciplines;

import jakarta.validation.constraints.Size;

public record DisciplinesUpdateRequest(
        @Size(min = 1, max = 255) String discipline,
        @Size(min = 1, max = 255) String course,
        @Size(min = 1, max = 10) String codClass
) {
}
