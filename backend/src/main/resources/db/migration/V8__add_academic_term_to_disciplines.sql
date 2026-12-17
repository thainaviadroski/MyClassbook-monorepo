ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS academic_term VARCHAR(6);

ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_academic_term CHECK (academic_term ~ '^[0-9]{4}/[12]$');

CREATE INDEX IF NOT EXISTS idx_disciplines_academic_term ON disciplines (academic_term);
