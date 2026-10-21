package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Students;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentsRepository extends JpaRepository<Students, Long> {
}
