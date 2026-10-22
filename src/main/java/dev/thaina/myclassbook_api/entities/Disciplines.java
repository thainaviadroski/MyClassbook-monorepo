package dev.thaina.myclassbook_api.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(
        name = "disciplines",
        indexes = {
                @Index(name = "idx_disciplines_discipline", columnList = "discipline"),
                @Index(name = "idx_disciplines_course", columnList = "course"),
                @Index(name = "idx_disciplines_cod_class", columnList = "cod_class"),
                @Index(name = "idx_disciplines_discipline_course", columnList = "discipline ASC, course ASC")
        }
)
public class Disciplines {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "discipline")
    private String discipline;

    @Column(name = "course")
    private String course;

    @Column(name = "cod_class")
    private String codClasse;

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

    public Disciplines() {
    }

    private Disciplines(Builder builder) {
        this.id = builder.id;
        this.discipline = builder.discipline;
        this.course = builder.course;
        this.codClasse = builder.codClasse;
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

    public String getCourse() {
        return course;
    }

    public void setCourse(String course) {
        this.course = course;
    }

    public String getCodClasse() {
        return codClasse;
    }

    public void setCodClasse(String codClasse) {
        this.codClasse = codClasse;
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

    public static class Builder {

        private Long id;
        private String discipline;
        private String course;
        private String codClasse;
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

        public Builder course(String course) {
            this.course = course;
            return this;
        }

        public Builder codClasse(String codClasse) {
            this.codClasse = codClasse;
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
