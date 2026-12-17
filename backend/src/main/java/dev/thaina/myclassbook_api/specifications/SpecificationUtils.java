package dev.thaina.myclassbook_api.specifications;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

final class SpecificationUtils {

    private static final char LIKE_ESCAPE = '\\';

    private SpecificationUtils() {
    }

    static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String value) {
        String pattern = "%" + escapeLike(value.trim().toLowerCase()) + "%";
        return cb.like(cb.lower(field), pattern, LIKE_ESCAPE);
    }

    // Treat % and _ typed by the client as literal characters, not wildcards
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
