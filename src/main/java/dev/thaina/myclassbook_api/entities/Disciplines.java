package dev.thaina.myclassbook_api.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "disciplines")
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


}
