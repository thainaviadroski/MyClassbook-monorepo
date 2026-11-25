CREATE INDEX IF NOT EXISTS idx_courses_course ON courses (course);
CREATE INDEX IF NOT EXISTS idx_courses_university ON courses (university);

-- Same names as V5/V8 so these are no-ops where the indexes already exist (avoids duplicates)
CREATE INDEX IF NOT EXISTS idx_disciplines_discipline ON disciplines (discipline);
CREATE INDEX IF NOT EXISTS idx_disciplines_academic_term ON disciplines (academic_term);
CREATE INDEX IF NOT EXISTS idx_disciplines_course ON disciplines (course_id);
