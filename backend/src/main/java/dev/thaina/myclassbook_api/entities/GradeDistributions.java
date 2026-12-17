package dev.thaina.myclassbook_api.entities;

import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Grade distribution of one period of a discipline. All periods of a discipline share the same
 * {@link PeriodType}, allowed by the discipline's duration, and cover periods 1 to
 * {@code duration.periodsOf(periodType)} (see {@link dev.thaina.myclassbook_api.entities.enums.DisciplineDuration}).
 * Grades (other than RECOVERY) reference their period through (discipline_id, period).
 */
@Entity
@Table(
        name = "grade_distributions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_grade_distributions_discipline_period", columnNames = {"discipline_id", "period"})
)
public class GradeDistributions {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "discipline_id", nullable = false)
    private Disciplines discipline;

    @Enumerated(EnumType.STRING)
    @Column(name = "period_type", length = 20, nullable = false)
    private PeriodType periodType;

    @Column(name = "period", nullable = false)
    private Integer period;

    // Maximum grade a student can reach in this period
    @Column(name = "final_grade", precision = 4, scale = 2, nullable = false)
    private BigDecimal finalGrade;

    // Exam weight: an EXAM score (0 to 10) is worth score × examGrade / 10 in the period grade
    @Column(name = "exam_grade", precision = 4, scale = 2, nullable = false)
    private BigDecimal examGrade;

    // Maximum points from academic works (GradeType ASSIGNMENT / PROJECT / PARTICIPATION)
    @Column(name = "academic_works_grade", precision = 4, scale = 2, nullable = false)
    private BigDecimal academicWorksGrade;

    @Column(name = "created")
    @CreationTimestamp
    private LocalDateTime created;

    public GradeDistributions() {
    }

    private GradeDistributions(Builder builder) {
        this.id = builder.id;
        this.discipline = builder.discipline;
        this.periodType = builder.periodType;
        this.period = builder.period;
        this.finalGrade = builder.finalGrade;
        this.examGrade = builder.examGrade;
        this.academicWorksGrade = builder.academicWorksGrade;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Disciplines getDiscipline() {
        return discipline;
    }

    public void setDiscipline(Disciplines discipline) {
        this.discipline = discipline;
    }

    public PeriodType getPeriodType() {
        return periodType;
    }

    public void setPeriodType(PeriodType periodType) {
        this.periodType = periodType;
    }

    public Integer getPeriod() {
        return period;
    }

    public void setPeriod(Integer period) {
        this.period = period;
    }

    public BigDecimal getFinalGrade() {
        return finalGrade;
    }

    public void setFinalGrade(BigDecimal finalGrade) {
        this.finalGrade = finalGrade;
    }

    public BigDecimal getExamGrade() {
        return examGrade;
    }

    public void setExamGrade(BigDecimal examGrade) {
        this.examGrade = examGrade;
    }

    public BigDecimal getAcademicWorksGrade() {
        return academicWorksGrade;
    }

    public void setAcademicWorksGrade(BigDecimal academicWorksGrade) {
        this.academicWorksGrade = academicWorksGrade;
    }

    public LocalDateTime getCreated() {
        return created;
    }

    public void setCreated(LocalDateTime created) {
        this.created = created;
    }

    public static class Builder {

        private Long id;
        private Disciplines discipline;
        private PeriodType periodType;
        private Integer period;
        private BigDecimal finalGrade;
        private BigDecimal examGrade;
        private BigDecimal academicWorksGrade;

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder discipline(Disciplines discipline) {
            this.discipline = discipline;
            return this;
        }

        public Builder periodType(PeriodType periodType) {
            this.periodType = periodType;
            return this;
        }

        public Builder period(Integer period) {
            this.period = period;
            return this;
        }

        public Builder finalGrade(BigDecimal finalGrade) {
            this.finalGrade = finalGrade;
            return this;
        }

        public Builder examGrade(BigDecimal examGrade) {
            this.examGrade = examGrade;
            return this;
        }

        public Builder academicWorksGrade(BigDecimal academicWorksGrade) {
            this.academicWorksGrade = academicWorksGrade;
            return this;
        }

        public GradeDistributions build() {
            return new GradeDistributions(this);
        }
    }
}
