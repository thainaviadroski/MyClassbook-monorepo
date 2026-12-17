package dev.thaina.myclassbook_api.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "students")

public class Students {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name")
    private String name;

    @Column(name = "ra")
    private String ra;

    @Column(name = "created")
    @CreationTimestamp
    private LocalDateTime created;

    @ManyToMany(mappedBy = "students")
    private Set<Disciplines> disciplines = new HashSet<>();

    // A student has grades in each discipline they are enrolled in (see Grades)
    @OneToMany(mappedBy = "student")
    private Set<Grades> grades = new HashSet<>();

    public Students() {
    }

    private Students(Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.ra = builder.ra;
        this.disciplines = builder.disciplines;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRa() {
        return ra;
    }

    public void setRa(String ra) {
        this.ra = ra;
    }

    public LocalDateTime getCreated() {
        return created;
    }

    public void setCreated(LocalDateTime created) {
        this.created = created;
    }

    public Set<Disciplines> getDisciplines() {
        return disciplines;
    }

    public void setDisciplines(Set<Disciplines> disciplines) {
        this.disciplines = disciplines;
    }

    public Set<Grades> getGrades() {
        return grades;
    }

    public void setGrades(Set<Grades> grades) {
        this.grades = grades;
    }

    public static class Builder {

        private Long id;
        private String name;
        private String ra;
        private Set<Disciplines> disciplines = new HashSet<>();

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder ra(String ra) {
            this.ra = ra;
            return this;
        }

        public Builder disciplines(Set<Disciplines> disciplines) {
            this.disciplines = disciplines;
            return this;
        }

        public Students build() {
            return new Students(this);
        }
    }
}
