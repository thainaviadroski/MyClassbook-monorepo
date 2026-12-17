package dev.thaina.myclassbook_api.entities.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * How long a discipline lasts. The duration decides how its grades can be split into periods:
 * <ul>
 *   <li>SEMESTER (half a year): 2 bimonthly periods;</li>
 *   <li>ANNUAL (whole year): 2 semesters, 3 trimesters or 4 bimonthly periods.</li>
 * </ul>
 * Its default period type is the one used when a discipline is created without a grade distribution.
 */
public enum DisciplineDuration {
    SEMESTER(PeriodType.BIMONTHLY, Map.of(PeriodType.BIMONTHLY, 2)),
    ANNUAL(PeriodType.BIMONTHLY, Map.of(
            PeriodType.SEMESTER, 2,
            PeriodType.TRIMESTER, 3,
            PeriodType.BIMONTHLY, 4));

    private final PeriodType defaultPeriodType;
    private final Map<PeriodType, Integer> periodsByType;

    DisciplineDuration(PeriodType defaultPeriodType, Map<PeriodType, Integer> periodsByType) {
        this.defaultPeriodType = defaultPeriodType;
        this.periodsByType = Collections.unmodifiableMap(new EnumMap<>(periodsByType));
    }

    // Number of periods of the type in a discipline of this duration; empty when the type does not fit it
    public Optional<Integer> periodsOf(PeriodType type) {
        return Optional.ofNullable(periodsByType.get(type));
    }

    public Set<PeriodType> allowedPeriodTypes() {
        return periodsByType.keySet();
    }

    public PeriodType defaultPeriodType() {
        return defaultPeriodType;
    }

    public int defaultPeriods() {
        return periodsByType.get(defaultPeriodType);
    }
}
