CREATE INDEX IF NOT EXISTS idx_disciplines_discipline ON disciplines(discipline);
CREATE INDEX IF NOT EXISTS idx_disciplines_course ON disciplines(course_id);
CREATE INDEX IF NOT EXISTS idx_disciplines_cod_class ON disciplines(cod_class);
CREATE INDEX IF NOT EXISTS idx_disciplines_discipline_course ON disciplines(discipline,course_id);