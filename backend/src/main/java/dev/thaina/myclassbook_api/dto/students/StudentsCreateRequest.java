package dev.thaina.myclassbook_api.dto.students;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentsCreateRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 20) String ra
) {
}
