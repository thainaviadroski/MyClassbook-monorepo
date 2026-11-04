package dev.thaina.myclassbook_api.dto.grades;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record GradesResponse(
        Long id,
        Long studentId,
        String studentName,
        Long disciplineId,
        String discipline,
        BigDecimal grade,
        String description,
        LocalDateTime created
) {
}
