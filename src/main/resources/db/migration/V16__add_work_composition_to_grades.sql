-- Optional composition of an academic work grade (ASSIGNMENT / PROJECT / PARTICIPATION) made of a written part and
-- a presentation. When requirement_mode is set, grades.grade holds the result calculated by the application
-- (WorkGradeCalculator) from these columns. A NULL score means the part was not done, which differs from a 0.
ALTER TABLE grades ADD COLUMN IF NOT EXISTS written_score NUMERIC(4, 2);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS presentation_score NUMERIC(4, 2);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS written_weight NUMERIC(6, 4);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS presentation_weight NUMERIC(6, 4);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS requirement_mode VARCHAR(30);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS missing_part_policy VARCHAR(30);
ALTER TABLE grades ADD COLUMN IF NOT EXISTS zero_counts_as_missing BOOLEAN;

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_written_score
        CHECK (written_score IS NULL OR written_score BETWEEN 0 AND 10);

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_presentation_score
        CHECK (presentation_score IS NULL OR presentation_score BETWEEN 0 AND 10);

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_requirement_mode
        CHECK (requirement_mode IS NULL
            OR requirement_mode IN ('BOTH_REQUIRED', 'WRITTEN_REQUIRED_ONLY', 'PRESENTATION_REQUIRED_ONLY'));

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_missing_part_policy
        CHECK (missing_part_policy IS NULL
            OR missing_part_policy IN ('FIXED_WEIGHT', 'REDISTRIBUTE_TO_PRESENT'));

-- A composition belongs to academic works only and always has both weights and the zero rule
ALTER TABLE grades
    ADD CONSTRAINT ck_grades_composition
        CHECK (requirement_mode IS NULL
            OR (type IN ('ASSIGNMENT', 'PROJECT', 'PARTICIPATION')
                AND written_weight >= 0
                AND presentation_weight >= 0
                AND written_weight + presentation_weight > 0
                AND zero_counts_as_missing IS NOT NULL));
