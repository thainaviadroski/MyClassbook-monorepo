package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Students;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface StudentsRepository extends JpaRepository<Students, Long> {

    List<Students> findByRaIn(Collection<String> ras);
}
