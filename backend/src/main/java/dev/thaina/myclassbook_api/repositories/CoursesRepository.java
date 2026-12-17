package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Courses;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface CoursesRepository extends JpaRepository<Courses, Long>, JpaSpecificationExecutor<Courses> {

    @Override
    @EntityGraph(attributePaths = {"disciplines"})
    List<Courses> findAll();

    @Override
    @EntityGraph(attributePaths = {"disciplines"})
    List<Courses> findAll(Specification<Courses> spec);
}
