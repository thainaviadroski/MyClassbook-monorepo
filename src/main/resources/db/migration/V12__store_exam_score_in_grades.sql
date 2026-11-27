-- EXAM grades now store the score the student got on the exam (0 to 10); the API calculates
-- its value in the final grade as score × exam_grade / 10.
-- Until now the client sent the weighted value, so existing EXAM grades are converted back to the score:
--   grade = grade × 10 / exam_grade, 2 decimals, half up (ROUND on NUMERIC rounds half away from zero).
-- Grades of disciplines with exam_grade 0 or not configured cannot be converted: they keep their value
-- and are reported in the migration log.

DO $$
DECLARE
    skipped RECORD;
BEGIN
    FOR skipped IN
        SELECT g.id, g.discipline_id, g.grade, d.exam_grade
        FROM grades g
                 JOIN disciplines d ON d.id = g.discipline_id
        WHERE g.type = 'EXAM'
          AND (d.exam_grade IS NULL OR d.exam_grade = 0)
    LOOP
        RAISE WARNING 'V12: EXAM grade % (discipline %) kept as % because the discipline exam_grade is %',
            skipped.id, skipped.discipline_id, skipped.grade, COALESCE(skipped.exam_grade::text, 'NULL');
    END LOOP;
END $$;

UPDATE grades g
SET grade = ROUND(g.grade * 10 / d.exam_grade, 2)
FROM disciplines d
WHERE d.id = g.discipline_id
  AND g.type = 'EXAM'
  AND d.exam_grade > 0;
