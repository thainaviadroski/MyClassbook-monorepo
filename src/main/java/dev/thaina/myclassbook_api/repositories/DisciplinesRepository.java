package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DisciplinesRepository extends JpaRepository<Disciplines, Long> {

    @Override
    @EntityGraph(attributePaths = {"course"})
    List<Disciplines> findAll();

    boolean existsByIdAndStudentsId(Long id, Long studentId);
}
