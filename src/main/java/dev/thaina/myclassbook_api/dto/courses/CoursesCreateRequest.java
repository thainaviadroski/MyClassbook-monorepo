package dev.thaina.myclassbook_api.dto.courses;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CoursesCreateRequest(
        @NotBlank @Size(max = 255) String course,
        @NotBlank @Size(max = 255) String university,
        @NotBlank @Size(max = 255) String createBy
) {
}
