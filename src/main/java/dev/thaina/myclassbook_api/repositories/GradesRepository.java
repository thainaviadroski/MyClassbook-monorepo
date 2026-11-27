package dev.thaina.myclassbook_api.repositories;

import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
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

    // Whether the student already has a grade of this type in the discipline, other than the one being edited
    boolean existsByStudentIdAndDisciplineIdAndTypeAndIdNot(Long studentId, Long disciplineId,
                                                            GradeType type, Long excludeGradeId);

    // Sum of a student's grades of the given types in a discipline, ignoring the grade being edited
    @Query("""
            select coalesce(sum(g.grade), 0) from Grades g
            where g.student.id = :studentId
              and g.discipline.id = :disciplineId
              and g.type in :types
              and g.id <> :excludeGradeId
            """)
    BigDecimal sumGrades(@Param("studentId") Long studentId,
                         @Param("disciplineId") Long disciplineId,
                         @Param("types") Collection<GradeType> types,
                         @Param("excludeGradeId") Long excludeGradeId);
}
