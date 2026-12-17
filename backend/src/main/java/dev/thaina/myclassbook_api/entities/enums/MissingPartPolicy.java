package dev.thaina.myclassbook_api.entities.enums;

/**
 * What happens when the optional part of an academic work (written part or presentation) was not done.
 * <ul>
 *   <li>FIXED_WEIGHT: the missing part counts as 0 with its weight; the done part keeps its own weight.</li>
 *   <li>REDISTRIBUTE_TO_PRESENT: the done part takes 100% of the weight.</li>
 * </ul>
 */
public enum MissingPartPolicy {
    FIXED_WEIGHT,
    REDISTRIBUTE_TO_PRESENT
}
