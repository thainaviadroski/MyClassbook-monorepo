package dev.thaina.myclassbook_api.entities;

import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Entity
@Table(
        name = "disciplines",
        indexes = {
                @Index(name = "idx_disciplines_discipline", columnList = "discipline"),
                @Index(name = "idx_disciplines_course", columnList = "course_id"),
                @Index(name = "idx_disciplines_cod_class", columnList = "cod_class"),
                @Index(name = "idx_disciplines_academic_term", columnList = "academic_term"),
                @Index(name = "idx_disciplines_discipline_course", columnList = "discipline ASC, course_id ASC")
        }
)
public class Disciplines {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discipline")
    private String discipline;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_id", nullable = false)
    private Courses course;

    @Column(name = "cod_class")
    private String codClasse;

    @Column(name = "academic_term", length = 6)
    private String academicTerm;

    // Decides which grade distributions the discipline can have (see DisciplineDuration)
    @Enumerated(EnumType.STRING)
    @Column(name = "duration", length = 20, nullable = false)
    private DisciplineDuration duration;

    // Maximum grade of the extra recovery period, taken when the average of the periods is below 7
    @Column(name = "recovery_grade", precision = 4, scale = 2, nullable = false)
    private BigDecimal recoveryGrade;

    @Column(name = "created")
    @CreationTimestamp
    private LocalDateTime created;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "disciplines_students",
            joinColumns = @JoinColumn(name = "discipline_id"),
            inverseJoinColumns = @JoinColumn(name = "student_id")
    )
    private Set<Students> students = new HashSet<>();

    // Grades are given to a student within this discipline (see Grades)
    @OneToMany(mappedBy = "discipline")
    private Set<Grades> grades = new HashSet<>();

    /*
     * Grade distribution of each period (see GradeDistributions). Removed rows are deleted explicitly
     * (no orphanRemoval): grades reference them, and deleting the discipline removes them in the
     * database (ON DELETE CASCADE) together with the grades.
     */
    @OneToMany(mappedBy = "discipline", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @OrderBy("period ASC")
    private List<GradeDistributions> gradeDistributions = new ArrayList<>();

    public Disciplines() {
    }

    private Disciplines(Builder builder) {
        this.id = builder.id;
        this.discipline = builder.discipline;
        this.course = builder.course;
        this.codClasse = builder.codClasse;
        this.academicTerm = builder.academicTerm;
        this.duration = builder.duration;
        this.recoveryGrade = builder.recoveryGrade;
        this.students = builder.students;
        builder.gradeDistributions.forEach(this::addGradeDistribution);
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

    public String getDiscipline() {
        return discipline;
    }

    public void setDiscipline(String discipline) {
        this.discipline = discipline;
    }

    public Courses getCourse() {
        return course;
    }

    public void setCourse(Courses course) {
        this.course = course;
    }

    public String getCodClasse() {
        return codClasse;
    }

    public void setCodClasse(String codClasse) {
        this.codClasse = codClasse;
    }

    public String getAcademicTerm() {
        return academicTerm;
    }

    public void setAcademicTerm(String academicTerm) {
        this.academicTerm = academicTerm;
    }

    public DisciplineDuration getDuration() {
        return duration;
    }

    public void setDuration(DisciplineDuration duration) {
        this.duration = duration;
    }

    public BigDecimal getRecoveryGrade() {
        return recoveryGrade;
    }

    public void setRecoveryGrade(BigDecimal recoveryGrade) {
        this.recoveryGrade = recoveryGrade;
    }

    public LocalDateTime getCreated() {
        return created;
    }

    public void setCreated(LocalDateTime created) {
        this.created = created;
    }

    public Set<Students> getStudents() {
        return students;
    }

    public void setStudents(Set<Students> students) {
        this.students = students;
    }

    public Set<Grades> getGrades() {
        return grades;
    }

    public void setGrades(Set<Grades> grades) {
        this.grades = grades;
    }

    public List<GradeDistributions> getGradeDistributions() {
        return gradeDistributions;
    }

    public void addGradeDistribution(GradeDistributions distribution) {
        distribution.setDiscipline(this);
        gradeDistributions.add(distribution);
    }

    // Distribution of the given period, if the discipline has it
    public Optional<GradeDistributions> distributionFor(Integer period) {
        return gradeDistributions.stream()
                .filter(d -> Objects.equals(d.getPeriod(), period))
                .findFirst();
    }

    public static class Builder {

        private Long id;
        private String discipline;
        private Courses course;
        private String codClasse;
        private String academicTerm;
        private DisciplineDuration duration;
        private BigDecimal recoveryGrade;
        private List<GradeDistributions> gradeDistributions = new ArrayList<>();
        private Set<Students> students = new HashSet<>();

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder discipline(String discipline) {
            this.discipline = discipline;
            return this;
        }

        public Builder course(Courses course) {
            this.course = course;
            return this;
        }

        public Builder codClasse(String codClasse) {
            this.codClasse = codClasse;
            return this;
        }

        public Builder academicTerm(String academicTerm) {
            this.academicTerm = academicTerm;
            return this;
        }

        public Builder duration(DisciplineDuration duration) {
            this.duration = duration;
            return this;
        }

        public Builder recoveryGrade(BigDecimal recoveryGrade) {
            this.recoveryGrade = recoveryGrade;
            return this;
        }

        public Builder gradeDistributions(List<GradeDistributions> gradeDistributions) {
            this.gradeDistributions = gradeDistributions;
            return this;
        }

        public Builder students(Set<Students> students) {
            this.students = students;
            return this;
        }

        public Disciplines build() {
            return new Disciplines(this);
        }
    }
}
