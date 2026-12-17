-- Optional custom formula of an academic work grade (ASSIGNMENT / PROJECT / PARTICIPATION): turns the value
-- entered into the points the work adds to the period grade, e.g. 'grade / 10 * 2'. Without a formula the
-- grade counts as is. The syntax is checked by the application (GradeFormula).
ALTER TABLE grades ADD COLUMN IF NOT EXISTS formula VARCHAR(200);

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_formula
        CHECK (formula IS NULL OR type IN ('ASSIGNMENT', 'PROJECT', 'PARTICIPATION'));
