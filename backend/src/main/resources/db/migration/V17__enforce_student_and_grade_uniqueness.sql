-- Existing duplicate rows must be reconciled before this migration can succeed.
ALTER TABLE students ADD CONSTRAINT uk_students_ra UNIQUE (ra);

CREATE UNIQUE INDEX uk_grades_exam_per_period
    ON grades (student_id, discipline_id, period)
    WHERE type = 'EXAM';

CREATE UNIQUE INDEX uk_grades_recovery_per_discipline
    ON grades (student_id, discipline_id)
    WHERE type = 'RECOVERY';
