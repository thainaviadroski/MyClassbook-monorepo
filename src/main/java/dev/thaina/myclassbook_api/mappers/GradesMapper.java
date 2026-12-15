package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.service.GradeWeights;
import org.springframework.stereotype.Component;

@Component
public class GradesMapper {

    public Grades toEntity(GradesCreateRequest request, Students student, Disciplines discipline) {
        return Grades.builder()
                .student(student)
                .discipline(discipline)
                .grade(request.grade())
                .type(request.type())
                .period(request.period())
                .formula(normalizeFormula(request.formula()))
                .description(request.description())
                .build();
    }

    public GradesResponse toResponse(Grades entity) {
        return new GradesResponse(
                entity.getId(),
                entity.getStudent().getId(),
                entity.getStudent().getName(),
                entity.getDiscipline().getId(),
                entity.getDiscipline().getDiscipline(),
                entity.getPeriod(),
                entity.getGrade(),
                GradeWeights.round(GradeWeights.weightedGrade(entity)),
                entity.getType(),
                entity.getFormula(),
                entity.getDescription(),
                entity.getCreated()
        );
    }

    public void updateEntity(Grades entity, GradesUpdateRequest request) {
        if (request.grade() != null) {
            entity.setGrade(request.grade());
        }
        if (request.type() != null) {
            entity.setType(request.type());
        }
        if (request.period() != null) {
            entity.setPeriod(request.period());
        }
        if (request.formula() != null) {
            entity.setFormula(normalizeFormula(request.formula()));
        }
        if (request.description() != null) {
            entity.setDescription(request.description());
        }
    }

    // A blank formula means no formula (on PATCH, "" removes it)
    private static String normalizeFormula(String formula) {
        return formula == null || formula.isBlank() ? null : formula.strip();
    }
}
