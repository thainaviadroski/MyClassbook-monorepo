package dev.thaina.myclassbook_api.dto.disciplines;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DisciplinesCreateRequest(
        @NotBlank @Size(max = 255) String discipline,
        @NotBlank @Size(max = 255) String course,
        @NotBlank @Size(max = 10) String codClass
) {
}
