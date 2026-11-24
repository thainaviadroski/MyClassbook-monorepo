package dev.thaina.myclassbook_api.dto.disciplines;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DisciplinesResponse(
        Long id,
        String discipline,
        Long courseId,
        String course,
        String codClass,
        String academicTerm,
        BigDecimal finalGrade,
        BigDecimal examGrade,
        BigDecimal academicWorksGrade,
        LocalDateTime created
) {
}
