package dev.thaina.myclassbook_api.entities.enums;

import java.util.EnumSet;
import java.util.Set;

public enum GradeType {
    EXAM,
    ASSIGNMENT,
    PROJECT,
    PARTICIPATION,
    RECOVERY;

    // Exam score (0 to 10), worth score × examGrade / 10 in the final grade; one per student and discipline
    public static final Set<GradeType> EXAM_TYPES = EnumSet.of(EXAM);

    // Grades that add up to the discipline's academicWorksGrade limit
    public static final Set<GradeType> ACADEMIC_WORK_TYPES = EnumSet.of(ASSIGNMENT, PROJECT, PARTICIPATION);

    public boolean isExam() {
        return EXAM_TYPES.contains(this);
    }

    public boolean isAcademicWork() {
        return ACADEMIC_WORK_TYPES.contains(this);
    }
}
