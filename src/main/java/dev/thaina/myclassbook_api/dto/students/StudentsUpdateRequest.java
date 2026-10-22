package dev.thaina.myclassbook_api.dto.students;

import jakarta.validation.constraints.Size;

public record StudentsUpdateRequest(
        @Size(min = 1, max = 255) String name,
        @Size(min = 1, max = 20) String ra
) {
}
