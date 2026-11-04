CREATE TABLE IF NOT EXISTS disciplines_students(
    discipline_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    PRIMARY KEY (discipline_id, student_id),
    CONSTRAINT fk_disciplines_students_discipline FOREIGN KEY (discipline_id) REFERENCES disciplines(id) ON DELETE CASCADE,
    CONSTRAINT fk_disciplines_students_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE
);
