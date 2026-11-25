package dev.thaina.myclassbook_api.dto.grades;

import dev.thaina.myclassbook_api.entities.enums.GradeType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record GradesResponse(
        Long id,
        Long studentId,
        String studentName,
        Long disciplineId,
        String discipline,
        BigDecimal grade,
        GradeType type,
        String description,
        LocalDateTime created
) {
}
