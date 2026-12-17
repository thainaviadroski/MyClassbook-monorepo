CREATE TABLE IF NOT EXISTS disciplines(
    id BIGSERIAL PRIMARY KEY,
    discipline VARCHAR(255) NOT NULL,
    course_id BIGINT NOT NULL,
    cod_class VARCHAR(10) NOT NULL,
    final_grade NUMERIC(4,2),
    exam_grade NUMERIC(4,2),
    academic_works_grade NUMERIC(4,2),
    created TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_disciplines_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT ck_disciplines_final_grade CHECK (final_grade >= 0 AND final_grade <= 10),
    CONSTRAINT ck_disciplines_exam_grade CHECK (exam_grade >= 0 AND exam_grade <= 10),
    CONSTRAINT ck_disciplines_academic_works_grade CHECK (academic_works_grade >= 0 AND academic_works_grade <= 10)
);