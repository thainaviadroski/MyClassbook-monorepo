package dev.thaina.myclassbook_api.dto.disciplines;

import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DisciplinesResponse(
        Long id,
        String discipline,
        Long courseId,
        String course,
        String codClass,
        String academicTerm,
        DisciplineDuration duration,
        BigDecimal recoveryGrade,
        List<GradeDistributionResponse> gradeDistributions,
        LocalDateTime created
) {
}
