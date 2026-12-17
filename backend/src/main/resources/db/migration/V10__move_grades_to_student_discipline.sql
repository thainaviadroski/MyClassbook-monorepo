-- Grades belong to a student within a discipline (table "grades"), not to the discipline itself.

-- 1. Remove the discipline-level grade columns (their CHECK constraints are dropped with them)
ALTER TABLE disciplines DROP COLUMN IF EXISTS final_grade;
ALTER TABLE disciplines DROP COLUMN IF EXISTS exam_grade;
ALTER TABLE disciplines DROP COLUMN IF EXISTS academic_works_grade;

-- 2. A grade can only exist for a student enrolled in the discipline.
--    Enroll any student that already has grades but is missing from disciplines_students,
--    so existing data satisfies the new constraint instead of failing the migration.
INSERT INTO disciplines_students (discipline_id, student_id)
SELECT DISTINCT g.discipline_id, g.student_id
FROM grades g
ON CONFLICT DO NOTHING;

ALTER TABLE grades
    ADD CONSTRAINT fk_grades_enrollment
        FOREIGN KEY (discipline_id, student_id)
            REFERENCES disciplines_students (discipline_id, student_id)
            ON DELETE CASCADE;

-- 3. Grade type is required from now on (existing rows without a type default to EXAM)
UPDATE grades SET type = 'EXAM' WHERE type IS NULL;
ALTER TABLE grades ALTER COLUMN type SET NOT NULL;
ALTER TABLE grades
    ADD CONSTRAINT ck_grades_type
        CHECK (type IN ('EXAM', 'ASSIGNMENT', 'PROJECT', 'PARTICIPATION', 'RECOVERY'));
