package dev.thaina.myclassbook_api.dto.courses;

import jakarta.validation.constraints.Size;

public record CoursesUpdateRequest(
        @Size(min = 1, max = 255) String course,
        @Size(min = 1, max = 255) String university
) {
}
