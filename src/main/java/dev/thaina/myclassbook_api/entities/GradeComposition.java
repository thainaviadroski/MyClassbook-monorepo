package dev.thaina.myclassbook_api.entities;

import dev.thaina.myclassbook_api.entities.enums.MissingPartPolicy;
import dev.thaina.myclassbook_api.entities.enums.WorkRequirementMode;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;

/**
 * Parts of an academic work graded as a written part plus a presentation (see WorkGradeCalculator).
 * The grade's {@code grade} holds the result calculated from these values. A null score means the part
 * was not done, which is not the same as a 0.
 */
@Embeddable
public class GradeComposition {

    @Column(name = "written_score", precision = 4, scale = 2)
    private BigDecimal writtenScore;

    @Column(name = "presentation_score", precision = 4, scale = 2)
    private BigDecimal presentationScore;

    @Column(name = "written_weight", precision = 6, scale = 4)
    private BigDecimal writtenWeight;

    @Column(name = "presentation_weight", precision = 6, scale = 4)
    private BigDecimal presentationWeight;

    @Enumerated(EnumType.STRING)
    @Column(name = "requirement_mode", length = 30)
    private WorkRequirementMode requirementMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "missing_part_policy", length = 30)
    private MissingPartPolicy missingPartPolicy;

    @Column(name = "zero_counts_as_missing")
    private Boolean zeroCountsAsMissing;

    public GradeComposition() {
    }

    public GradeComposition(BigDecimal writtenScore, BigDecimal presentationScore,
                            BigDecimal writtenWeight, BigDecimal presentationWeight,
                            WorkRequirementMode requirementMode, MissingPartPolicy missingPartPolicy,
                            Boolean zeroCountsAsMissing) {
        this.writtenScore = writtenScore;
        this.presentationScore = presentationScore;
        this.writtenWeight = writtenWeight;
        this.presentationWeight = presentationWeight;
        this.requirementMode = requirementMode;
        this.missingPartPolicy = missingPartPolicy;
        this.zeroCountsAsMissing = zeroCountsAsMissing;
    }

    public BigDecimal getWrittenScore() {
        return writtenScore;
    }

    public void setWrittenScore(BigDecimal writtenScore) {
        this.writtenScore = writtenScore;
    }

    public BigDecimal getPresentationScore() {
        return presentationScore;
    }

    public void setPresentationScore(BigDecimal presentationScore) {
        this.presentationScore = presentationScore;
    }

    public BigDecimal getWrittenWeight() {
        return writtenWeight;
    }

    public void setWrittenWeight(BigDecimal writtenWeight) {
        this.writtenWeight = writtenWeight;
    }

    public BigDecimal getPresentationWeight() {
        return presentationWeight;
    }

    public void setPresentationWeight(BigDecimal presentationWeight) {
        this.presentationWeight = presentationWeight;
    }

    public WorkRequirementMode getRequirementMode() {
        return requirementMode;
    }

    public void setRequirementMode(WorkRequirementMode requirementMode) {
        this.requirementMode = requirementMode;
    }

    public MissingPartPolicy getMissingPartPolicy() {
        return missingPartPolicy;
    }

    public void setMissingPartPolicy(MissingPartPolicy missingPartPolicy) {
        this.missingPartPolicy = missingPartPolicy;
    }

    public Boolean getZeroCountsAsMissing() {
        return zeroCountsAsMissing;
    }

    public void setZeroCountsAsMissing(Boolean zeroCountsAsMissing) {
        this.zeroCountsAsMissing = zeroCountsAsMissing;
    }
}
