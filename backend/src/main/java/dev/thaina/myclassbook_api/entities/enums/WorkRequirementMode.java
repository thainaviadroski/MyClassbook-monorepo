package dev.thaina.myclassbook_api.entities.enums;

/**
 * Which parts of an academic work made of a written part and a presentation are required.
 * A required part that is missing makes the whole work worth 0 (see WorkGradeCalculator).
 */
public enum WorkRequirementMode {
    BOTH_REQUIRED,
    WRITTEN_REQUIRED_ONLY,
    PRESENTATION_REQUIRED_ONLY;

    public boolean requiresWritten() {
        return this != PRESENTATION_REQUIRED_ONLY;
    }

    public boolean requiresPresentation() {
        return this != WRITTEN_REQUIRED_ONLY;
    }
}
