package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DisciplinesMapper {

    // distributions: the request's, or the duration's default when the request has none (see DisciplinesService)
    public Disciplines toEntity(DisciplinesCreateRequest request, Courses course,
                                List<GradeDistributionRequest> distributions) {
        return Disciplines.builder()
                .discipline(request.discipline())
                .course(course)
                .codClasse(request.codClass())
                .academicTerm(request.academicTerm())
                .duration(request.duration())
                .recoveryGrade(request.recoveryGrade())
                .gradeDistributions(new ArrayList<>(distributions.stream()
                        .map(this::toDistribution)
                        .toList()))
                .build();
    }

    public GradeDistributions toDistribution(GradeDistributionRequest request) {
        return GradeDistributions.builder()
                .periodType(request.periodType())
                .period(request.period())
                .finalGrade(request.finalGrade())
                .examGrade(request.examGrade())
                .academicWorksGrade(request.academicWorksGrade())
                .build();
    }

    // Applies the limits of a period that already exists (matched by period number)
    public void updateDistribution(GradeDistributions entity, GradeDistributionRequest request) {
        entity.setPeriodType(request.periodType());
        entity.setFinalGrade(request.finalGrade());
        entity.setExamGrade(request.examGrade());
        entity.setAcademicWorksGrade(request.academicWorksGrade());
    }

    public DisciplinesResponse toResponse(Disciplines entity) {
        return new DisciplinesResponse(
                entity.getId(),
                entity.getDiscipline(),
                entity.getCourse().getId(),
                entity.getCourse().getCourse(),
                entity.getCodClasse(),
                entity.getAcademicTerm(),
                entity.getDuration(),
                entity.getRecoveryGrade(),
                entity.getGradeDistributions().stream()
                        .map(this::toDistributionResponse)
                        .toList(),
                entity.getCreated()
        );
    }

    public GradeDistributionResponse toDistributionResponse(GradeDistributions entity) {
        return new GradeDistributionResponse(
                entity.getId(),
                entity.getPeriodType(),
                entity.getPeriod(),
                entity.getFinalGrade(),
                entity.getExamGrade(),
                entity.getAcademicWorksGrade()
        );
    }

    // Simple fields only; the grade distribution is replaced by DisciplinesService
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
        if (request.duration() != null) {
            entity.setDuration(request.duration());
        }
        if (request.recoveryGrade() != null) {
            entity.setRecoveryGrade(request.recoveryGrade());
        }
    }
}
