package dev.thaina.myclassbook_api.entities;

import dev.thaina.myclassbook_api.entities.enums.GradeType;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "grades",
        indexes = {
                @Index(name = "idx_grades_student_discipline", columnList = "student_id, discipline_id"),
                @Index(name = "idx_grades_discipline", columnList = "discipline_id"),
                @Index(name = "idx_grades_discipline_period", columnList = "discipline_id, period")
        }
)
public class Grades {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Students student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "discipline_id", nullable = false)
    private Disciplines discipline;

    @Column(name = "grade", precision = 4, scale = 2, nullable = false)
    private BigDecimal grade;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 30, nullable = false)
    private GradeType type;

    // Period of the discipline's grade distribution (GradeDistributions.period); null only for RECOVERY,
    // which belongs to the extra recovery period
    @Column(name = "period")
    private Integer period;

    // Optional custom formula of an academic work (see GradeFormula); null: the grade counts as is
    @Column(name = "formula", length = 200)
    private String formula;

    // Optional written part + presentation of an academic work; when present, grade is calculated from it
    // (see WorkGradeCalculator). Hibernate loads it as null when all its columns are null
    @Embedded
    private GradeComposition composition;

    @Column(name = "description", length = 100)
    private String description;

    @Column(name = "created")
    @CreationTimestamp
    private LocalDateTime created;

    public Grades() {
    }

    private Grades(Builder builder) {
        this.id = builder.id;
        this.student = builder.student;
        this.discipline = builder.discipline;
        this.grade = builder.grade;
        this.type = builder.type;
        this.period = builder.period;
        this.formula = builder.formula;
        this.composition = builder.composition;
        this.description = builder.description;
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

    public Students getStudent() {
        return student;
    }

    public void setStudent(Students student) {
        this.student = student;
    }

    public Disciplines getDiscipline() {
        return discipline;
    }

    public void setDiscipline(Disciplines discipline) {
        this.discipline = discipline;
    }

    public BigDecimal getGrade() {
        return grade;
    }

    public void setGrade(BigDecimal grade) {
        this.grade = grade;
    }

    public GradeType getType() {
        return type;
    }

    public void setType(GradeType type) {
        this.type = type;
    }

    public Integer getPeriod() {
        return period;
    }

    public void setPeriod(Integer period) {
        this.period = period;
    }

    public String getFormula() {
        return formula;
    }

    public void setFormula(String formula) {
        this.formula = formula;
    }

    public GradeComposition getComposition() {
        return composition;
    }

    public void setComposition(GradeComposition composition) {
        this.composition = composition;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDateTime getCreated() {
        return created;
    }

    public void setCreated(LocalDateTime created) {
        this.created = created;
    }

    public static class Builder {

        private Long id;
        private Students student;
        private Disciplines discipline;
        private BigDecimal grade;
        private GradeType type;
        private Integer period;
        private String formula;
        private GradeComposition composition;
        private String description;

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder student(Students student) {
            this.student = student;
            return this;
        }

        public Builder discipline(Disciplines discipline) {
            this.discipline = discipline;
            return this;
        }

        public Builder grade(BigDecimal grade) {
            this.grade = grade;
            return this;
        }

        public Builder type(GradeType type) {
            this.type = type;
            return this;
        }

        public Builder period(Integer period) {
            this.period = period;
            return this;
        }

        public Builder formula(String formula) {
            this.formula = formula;
            return this;
        }

        public Builder composition(GradeComposition composition) {
            this.composition = composition;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Grades build() {
            return new Grades(this);
        }
    }
}
