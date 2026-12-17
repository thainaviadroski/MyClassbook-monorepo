package dev.thaina.myclassbook_api.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "courses")
public class Courses {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course")
    private String course;

    @Column(name = "university")
    private String university;

    @Column(name = "created")
    @CreationTimestamp
    private LocalDateTime created;

    @Column(name = "create_by")
    private String createBy;

    @Column(name = "updated")
    @UpdateTimestamp
    private LocalDateTime updated;

    @OneToMany(mappedBy = "course")
    private Set<Disciplines> disciplines = new HashSet<>();

    public Courses() {
    }

    private Courses(Builder builder) {
        this.id = builder.id;
        this.course = builder.course;
        this.university = builder.university;
        this.createBy = builder.createBy;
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

    public String getCourse() {
        return course;
    }

    public void setCourse(String course) {
        this.course = course;
    }

    public String getUniversity() {
        return university;
    }

    public void setUniversity(String university) {
        this.university = university;
    }

    public LocalDateTime getCreated() {
        return created;
    }

    public void setCreated(LocalDateTime created) {
        this.created = created;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getUpdated() {
        return updated;
    }

    public void setUpdated(LocalDateTime updated) {
        this.updated = updated;
    }

    public Set<Disciplines> getDisciplines() {
        return disciplines;
    }

    public void setDisciplines(Set<Disciplines> disciplines) {
        this.disciplines = disciplines;
    }

    public static class Builder {

        private Long id;
        private String course;
        private String university;
        private String createBy;
        private Set<Disciplines> disciplines = new HashSet<>();

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder course(String course) {
            this.course = course;
            return this;
        }

        public Builder university(String university) {
            this.university = university;
            return this;
        }

        public Builder createBy(String createBy) {
            this.createBy = createBy;
            return this;
        }

        public Builder disciplines(Set<Disciplines> disciplines) {
            this.disciplines = disciplines;
            return this;
        }

        public Courses build() {
            return new Courses(this);
        }
    }
}
