package dev.thaina.myclassbook_api.dto.students;

import java.time.LocalDateTime;

public record StudentsResponse(
        Long id,
        String name,
        String ra,
        LocalDateTime created
) {
}
