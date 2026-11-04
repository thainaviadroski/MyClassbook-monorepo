package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Grades;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GradesRepository extends JpaRepository<Grades, Long> {

    @Override
    @EntityGraph(attributePaths = {"student", "discipline"})
    List<Grades> findAll();

    @EntityGraph(attributePaths = {"student", "discipline"})
    List<Grades> findByStudentId(Long studentId);

    @EntityGraph(attributePaths = {"student", "discipline"})
    List<Grades> findByDisciplineId(Long disciplineId);

    @EntityGraph(attributePaths = {"student", "discipline"})
    List<Grades> findByStudentIdAndDisciplineId(Long studentId, Long disciplineId);
}
