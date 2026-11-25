package dev.thaina.myclassbook_api.specifications;

import dev.thaina.myclassbook_api.entities.Disciplines;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class DisciplinesSpecifications {

    private DisciplinesSpecifications() {
    }

    public static Specification<Disciplines> withFilters(String discipline, String academicTerm, Long courseId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (SpecificationUtils.hasText(discipline)) {
                predicates.add(SpecificationUtils.containsIgnoreCase(cb, root.get("discipline"), discipline));
            }
            if (SpecificationUtils.hasText(academicTerm)) {
                predicates.add(cb.equal(root.get("academicTerm"), academicTerm.trim()));
            }
            if (courseId != null) {
                // Compares the FK column directly, no join to courses needed
                predicates.add(cb.equal(root.get("course").get("id"), courseId));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
