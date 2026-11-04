CREATE TABLE IF NOT EXISTS grades(
    id BIGSERIAL PRIMARY KEY,
    student_id BIGINT NOT NULL,
    discipline_id BIGINT NOT NULL,
    grade NUMERIC(4,2) NOT NULL,
    description VARCHAR(100),
    created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_grades_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
    CONSTRAINT fk_grades_discipline FOREIGN KEY (discipline_id) REFERENCES disciplines(id) ON DELETE CASCADE,
    CONSTRAINT ck_grades_grade CHECK (grade >= 0 AND grade <= 10)
);

CREATE INDEX IF NOT EXISTS idx_grades_student_discipline ON grades(student_id, discipline_id);
CREATE INDEX IF NOT EXISTS idx_grades_discipline ON grades(discipline_id);
