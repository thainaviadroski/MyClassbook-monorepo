-- Duration of the discipline: SEMESTER (2 BIMONTHLY periods) or ANNUAL (2 SEMESTER, 3 TRIMESTER or 4 BIMONTHLY
-- periods). The allowed distributions per duration are checked by the application.
-- Existing disciplines become ANNUAL: every distribution created so far is valid for it.
ALTER TABLE disciplines ADD COLUMN IF NOT EXISTS duration VARCHAR(20) NOT NULL DEFAULT 'ANNUAL';
ALTER TABLE disciplines ALTER COLUMN duration DROP DEFAULT;
ALTER TABLE disciplines
    ADD CONSTRAINT ck_disciplines_duration CHECK (duration IN ('SEMESTER', 'ANNUAL'));
