package dev.thaina.myclassbook_api.dto.disciplines;

import dev.thaina.myclassbook_api.entities.enums.PeriodType;

import java.math.BigDecimal;

public record GradeDistributionResponse(
        Long id,
        PeriodType periodType,
        Integer period,
        BigDecimal finalGrade,
        BigDecimal examGrade,
        BigDecimal academicWorksGrade
) {
}
