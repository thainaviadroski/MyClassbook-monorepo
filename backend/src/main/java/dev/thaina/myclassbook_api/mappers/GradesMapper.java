package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.grades.GradeCompositionRequest;
import dev.thaina.myclassbook_api.dto.grades.GradeCompositionResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeComposition;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.service.GradeWeights;
import dev.thaina.myclassbook_api.service.WorkGradeCalculator;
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
                .composition(toComposition(request.composition()))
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
                toCompositionResponse(entity.getComposition()),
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
        // The composition is replaced as a whole: inside it, a null score means "part not done", not "unchanged"
        if (request.composition() != null) {
            entity.setComposition(toComposition(request.composition()));
        }
        if (request.description() != null) {
            entity.setDescription(request.description());
        }
    }

    // Input of WorkGradeCalculator for a stored composition
    public static WorkGradeCalculator.Input toCalculatorInput(GradeComposition composition) {
        return new WorkGradeCalculator.Input(
                composition.getWrittenScore(),
                composition.getPresentationScore(),
                composition.getWrittenWeight(),
                composition.getPresentationWeight(),
                composition.getRequirementMode(),
                composition.getMissingPartPolicy(),
                Boolean.TRUE.equals(composition.getZeroCountsAsMissing()));
    }

    private static GradeComposition toComposition(GradeCompositionRequest request) {
        if (request == null) {
            return null;
        }
        return new GradeComposition(
                request.writtenScore(),
                request.presentationScore(),
                request.writtenWeight(),
                request.presentationWeight(),
                request.requirementMode(),
                request.missingPartPolicy(),
                Boolean.TRUE.equals(request.zeroCountsAsMissing()));
    }

    // The breakdown is not stored: it is recalculated (pure and cheap) from the stored parts
    private static GradeCompositionResponse toCompositionResponse(GradeComposition composition) {
        if (composition == null) {
            return null;
        }
        WorkGradeCalculator.Result result = WorkGradeCalculator.calculate(toCalculatorInput(composition));
        return new GradeCompositionResponse(
                composition.getWrittenScore(),
                composition.getPresentationScore(),
                composition.getWrittenWeight(),
                composition.getPresentationWeight(),
                composition.getRequirementMode(),
                composition.getMissingPartPolicy(),
                Boolean.TRUE.equals(composition.getZeroCountsAsMissing()),
                result.outcome(),
                result.effectiveWrittenWeight(),
                result.effectivePresentationWeight(),
                result.weightsNormalized(),
                result.reason());
    }

    // A blank formula means no formula (on PATCH, "" removes it)
    private static String normalizeFormula(String formula) {
        return formula == null || formula.isBlank() ? null : formula.strip();
    }
}
