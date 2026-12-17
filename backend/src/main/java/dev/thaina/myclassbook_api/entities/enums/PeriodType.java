package dev.thaina.myclassbook_api.entities.enums;

/**
 * How a discipline's grades are split along its duration; each period has its own grade distribution.
 * The number of periods depends on the discipline's {@link DisciplineDuration}.
 */
public enum PeriodType {
    SEMESTER,
    TRIMESTER,
    BIMONTHLY
}
