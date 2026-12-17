package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DisciplinesRepository extends JpaRepository<Disciplines, Long>, JpaSpecificationExecutor<Disciplines> {

    @Override
    @EntityGraph(attributePaths = {"course", "gradeDistributions"})
    List<Disciplines> findAll();

    @Override
    @EntityGraph(attributePaths = {"course", "gradeDistributions"})
    List<Disciplines> findAll(Specification<Disciplines> spec);

    // PostgreSQL releases this shared academic write lock on commit or rollback.
    @Query(value = "SELECT 1 FROM pg_advisory_xact_lock(785411, 1)", nativeQuery = true)
    int lockAcademicWrites();

    boolean existsByIdAndStudentsId(Long id, Long studentId);
}
