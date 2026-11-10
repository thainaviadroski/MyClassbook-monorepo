package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Courses;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoursesRepository extends JpaRepository<Courses, Long> {

    @Override
    @EntityGraph(attributePaths = {"disciplines"})
    List<Courses> findAll();
}
