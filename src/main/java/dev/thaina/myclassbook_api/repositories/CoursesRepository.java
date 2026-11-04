package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Courses;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoursesRepository extends JpaRepository<Courses, Long> {
}
