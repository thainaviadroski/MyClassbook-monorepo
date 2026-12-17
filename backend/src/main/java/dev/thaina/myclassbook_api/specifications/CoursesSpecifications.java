package dev.thaina.myclassbook_api.specifications;

import dev.thaina.myclassbook_api.entities.Courses;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class CoursesSpecifications {

    private CoursesSpecifications() {
    }

    public static Specification<Courses> withFilters(String course, String university) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (SpecificationUtils.hasText(course)) {
                predicates.add(SpecificationUtils.containsIgnoreCase(cb, root.get("course"), course));
            }
            if (SpecificationUtils.hasText(university)) {
                predicates.add(SpecificationUtils.containsIgnoreCase(cb, root.get("university"), university));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
