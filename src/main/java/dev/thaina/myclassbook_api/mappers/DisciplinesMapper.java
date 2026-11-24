package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.stereotype.Component;

@Component
public class DisciplinesMapper {

    public Disciplines toEntity(DisciplinesCreateRequest request, Courses course) {
        return Disciplines.builder()
                .discipline(request.discipline())
                .course(course)
                .codClasse(request.codClass())
                .academicTerm(request.academicTerm())
                .finalGrade(request.finalGrade())
                .examGrade(request.examGrade())
                .academicWorksGrade(request.academicWorksGrade())
                .build();
    }

    public DisciplinesResponse toResponse(Disciplines entity) {
        return new DisciplinesResponse(
                entity.getId(),
                entity.getDiscipline(),
                entity.getCourse().getId(),
                entity.getCourse().getCourse(),
                entity.getCodClasse(),
                entity.getAcademicTerm(),
                entity.getFinalGrade(),
                entity.getExamGrade(),
                entity.getAcademicWorksGrade(),
                entity.getCreated()
        );
    }

    public void updateEntity(Disciplines entity, DisciplinesUpdateRequest request) {
        if (request.discipline() != null) {
            entity.setDiscipline(request.discipline());
        }
        if (request.codClass() != null) {
            entity.setCodClasse(request.codClass());
        }
        if (request.academicTerm() != null) {
            entity.setAcademicTerm(request.academicTerm());
        }
        if (request.finalGrade() != null) {
            entity.setFinalGrade(request.finalGrade());
        }
        if (request.examGrade() != null) {
            entity.setExamGrade(request.examGrade());
        }
        if (request.academicWorksGrade() != null) {
            entity.setAcademicWorksGrade(request.academicWorksGrade());
        }
    }
}
