package dev.thaina.myclassbook_api.dto.disciplines;

import java.time.LocalDateTime;

public record DisciplinesResponse(
        Long id,
        String discipline,
        Long courseId,
        String course,
        String codClass,
        String academicTerm,
        LocalDateTime created
) {
}
