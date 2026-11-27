package dev.thaina.myclassbook_api.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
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

    // Maximum final grade a student can reach in this discipline
    @Column(name = "final_grade", precision = 4, scale = 2)
    private BigDecimal finalGrade;

    // Exam weight: an EXAM score (0 to 10) is worth score × examGrade / 10 in the final grade
    @Column(name = "exam_grade", precision = 4, scale = 2)
    private BigDecimal examGrade;

    // Maximum points from academic works (GradeType ASSIGNMENT / PROJECT / PARTICIPATION)
    @Column(name = "academic_works_grade", precision = 4, scale = 2)
    private BigDecimal academicWorksGrade;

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

    public Disciplines() {
    }

    private Disciplines(Builder builder) {
        this.id = builder.id;
        this.discipline = builder.discipline;
        this.course = builder.course;
        this.codClasse = builder.codClasse;
        this.academicTerm = builder.academicTerm;
        this.finalGrade = builder.finalGrade;
        this.examGrade = builder.examGrade;
        this.academicWorksGrade = builder.academicWorksGrade;
        this.students = builder.students;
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

    public static class Builder {

        private Long id;
        private String discipline;
        private Courses course;
        private String codClasse;
        private String academicTerm;
        private BigDecimal finalGrade;
        private BigDecimal examGrade;
        private BigDecimal academicWorksGrade;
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

        public Builder students(Set<Students> students) {
            this.students = students;
            return this;
        }

        public Disciplines build() {
            return new Disciplines(this);
        }
    }
}
