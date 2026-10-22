package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DisciplinesRepository extends JpaRepository<Disciplines, Long> {
}
