package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface DisciplinesRepository extends JpaRepository<Disciplines, Long>, JpaSpecificationExecutor<Disciplines> {

    @Override
    @EntityGraph(attributePaths = {"course", "gradeDistributions"})
    List<Disciplines> findAll();

    @Override
    @EntityGraph(attributePaths = {"course", "gradeDistributions"})
    List<Disciplines> findAll(Specification<Disciplines> spec);

    boolean existsByIdAndStudentsId(Long id, Long studentId);
}
