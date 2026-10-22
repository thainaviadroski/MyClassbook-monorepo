package dev.thaina.myclassbook_api.dto.disciplines;

import java.time.LocalDateTime;

public record DisciplinesResponse(
        Long id,
        String discipline,
        String course,
        String codClass,
        LocalDateTime created
) {
}
