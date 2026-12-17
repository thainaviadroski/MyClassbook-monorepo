-- Grade parameters of a discipline (re-added after V10 removed them):
--   final_grade          -> maximum final grade a student can reach in the discipline
--   exam_grade           -> maximum points from exams (EXAM / RECOVERY grades)
--   academic_works_grade -> maximum points from academic works (ASSIGNMENT / PROJECT / PARTICIPATION grades)
-- The student's final grade is calculated from the grades table using these limits.
ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS final_grade NUMERIC(4,2);
ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS exam_grade NUMERIC(4,2);
ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS academic_works_grade NUMERIC(4,2);

ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_final_grade CHECK (final_grade >= 0 AND final_grade <= 10);
ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_exam_grade CHECK (exam_grade >= 0 AND exam_grade <= 10);
ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_academic_works_grade CHECK (academic_works_grade >= 0 AND academic_works_grade <= 10);
-- The two parts cannot add up to more than the final grade
ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_grade_limits
        CHECK (exam_grade + academic_works_grade <= final_grade);
