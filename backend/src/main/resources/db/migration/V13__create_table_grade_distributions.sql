-- The grade distribution moves from the disciplines table to grade_distributions: a discipline has one
-- row per period, all of the same period_type (SEMESTER: periods 1-2, TRIMESTER: 1-3, BIMONTHLY: 1-4).
-- Grades (except RECOVERY) belong to a period; RECOVERY is the extra recovery period, taken when the
-- average of the periods is below 7, and is limited by the new disciplines.recovery_grade.

-- 1. Distribution of each period
CREATE TABLE IF NOT EXISTS grade_distributions (
    id                   BIGSERIAL PRIMARY KEY,
    discipline_id        BIGINT       NOT NULL,
    period_type          VARCHAR(20)  NOT NULL,
    period               INTEGER      NOT NULL,
    final_grade          NUMERIC(4,2) NOT NULL,
    exam_grade           NUMERIC(4,2) NOT NULL,
    academic_works_grade NUMERIC(4,2) NOT NULL,
    created              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_grade_distributions_discipline
        FOREIGN KEY (discipline_id) REFERENCES disciplines (id) ON DELETE CASCADE,
    -- Also the target of fk_grades_distribution, and the index for lookups by discipline
    CONSTRAINT uk_grade_distributions_discipline_period UNIQUE (discipline_id, period),
    CONSTRAINT ck_grade_distributions_period_type
        CHECK (period_type IN ('SEMESTER', 'TRIMESTER', 'BIMONTHLY')),
    CONSTRAINT ck_grade_distributions_period CHECK (
        (period_type = 'SEMESTER' AND period BETWEEN 1 AND 2)
            OR (period_type = 'TRIMESTER' AND period BETWEEN 1 AND 3)
            OR (period_type = 'BIMONTHLY' AND period BETWEEN 1 AND 4)),
    CONSTRAINT ck_grade_distributions_final_grade CHECK (final_grade >= 0 AND final_grade <= 10),
    CONSTRAINT ck_grade_distributions_exam_grade CHECK (exam_grade >= 0 AND exam_grade <= 10),
    CONSTRAINT ck_grade_distributions_academic_works_grade
        CHECK (academic_works_grade >= 0 AND academic_works_grade <= 10),
    CONSTRAINT ck_grade_distributions_limits CHECK (exam_grade + academic_works_grade <= final_grade)
);

-- 2. Existing limits become period 1 of a SEMESTER distribution. Limits that were not configured are filled
--    so the row satisfies the constraints: finalGrade 10, examGrade what academic works leave free,
--    academicWorksGrade what the exam leaves free. Those disciplines are reported in the migration log.
DO $$
DECLARE
    incomplete RECORD;
BEGIN
    FOR incomplete IN
        SELECT id, final_grade, exam_grade, academic_works_grade
        FROM disciplines
        WHERE final_grade IS NULL OR exam_grade IS NULL OR academic_works_grade IS NULL
    LOOP
        RAISE WARNING 'V13: discipline % had incomplete grade limits (final %, exam %, works %); missing values were filled',
            incomplete.id, COALESCE(incomplete.final_grade::text, 'NULL'),
            COALESCE(incomplete.exam_grade::text, 'NULL'), COALESCE(incomplete.academic_works_grade::text, 'NULL');
    END LOOP;
END $$;

INSERT INTO grade_distributions (discipline_id, period_type, period, final_grade, exam_grade, academic_works_grade)
SELECT r.id, 'SEMESTER', 1, r.final_grade, LEAST(r.exam_grade, r.final_grade - r.works), r.works
FROM (
    SELECT f.id, f.final_grade, f.exam_grade,
           LEAST(COALESCE(f.academic_works_grade, GREATEST(f.final_grade - f.exam_grade, 0)), f.final_grade) AS works
    FROM (
        SELECT d.id,
               COALESCE(d.final_grade, 10) AS final_grade,
               COALESCE(d.exam_grade, GREATEST(COALESCE(d.final_grade, 10) - COALESCE(d.academic_works_grade, 0), 0))
                   AS exam_grade,
               d.academic_works_grade
        FROM disciplines d
    ) f
) r;

-- A SEMESTER distribution has two periods: period 2 starts with the same limits as period 1
INSERT INTO grade_distributions (discipline_id, period_type, period, final_grade, exam_grade, academic_works_grade)
SELECT discipline_id, period_type, 2, final_grade, exam_grade, academic_works_grade
FROM grade_distributions
WHERE period = 1;

-- 3. Maximum grade of the extra recovery period (required; existing disciplines start at 10)
ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS recovery_grade NUMERIC(4,2) NOT NULL DEFAULT 10;
ALTER TABLE disciplines ALTER COLUMN recovery_grade DROP DEFAULT;
ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_recovery_grade CHECK (recovery_grade >= 0 AND recovery_grade <= 10);

-- The limits now live in grade_distributions (their CHECK constraints are dropped with them)
ALTER TABLE disciplines DROP COLUMN IF EXISTS final_grade;
ALTER TABLE disciplines DROP COLUMN IF EXISTS exam_grade;
ALTER TABLE disciplines DROP COLUMN IF EXISTS academic_works_grade;

-- 4. Each grade belongs to a period of its discipline's distribution; existing grades go to period 1.
--    RECOVERY grades belong to the extra recovery period and have no period.
ALTER TABLE grades ADD COLUMN IF NOT EXISTS period INTEGER;
UPDATE grades SET period = 1 WHERE type <> 'RECOVERY';
UPDATE grades SET period = NULL WHERE type = 'RECOVERY';

ALTER TABLE grades
    ADD CONSTRAINT ck_grades_period CHECK ((type = 'RECOVERY') = (period IS NULL));

-- The period must exist in the discipline's distribution (not checked while period is NULL)
ALTER TABLE grades
    ADD CONSTRAINT fk_grades_distribution
        FOREIGN KEY (discipline_id, period) REFERENCES grade_distributions (discipline_id, period);

CREATE INDEX IF NOT EXISTS idx_grades_discipline_period ON grades (discipline_id, period);
