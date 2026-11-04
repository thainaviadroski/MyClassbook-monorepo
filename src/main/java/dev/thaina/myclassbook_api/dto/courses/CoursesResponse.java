package dev.thaina.myclassbook_api.dto.courses;

import java.time.LocalDateTime;

public record CoursesResponse(
        Long id,
        String course,
        String university,
        LocalDateTime created,
        String createBy,
        LocalDateTime updated
) {
}
