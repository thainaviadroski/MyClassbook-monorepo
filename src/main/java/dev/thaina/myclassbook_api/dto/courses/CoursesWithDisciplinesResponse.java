package dev.thaina.myclassbook_api.dto.courses;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;

import java.time.LocalDateTime;
import java.util.List;

public record CoursesWithDisciplinesResponse(
        Long id,
        String course,
        String university,
        LocalDateTime created,
        String createBy,
        LocalDateTime updated,
        List<DisciplinesResponse> disciplines
) {
}
