ALTER TABLE professors ADD COLUMN priority bigint;

WITH ordered AS (
    SELECT id, row_number() OVER (ORDER BY deleted_at IS NOT NULL, created_at DESC, id DESC) AS position
    FROM professors
)
UPDATE professors p SET priority = ordered.position FROM ordered WHERE p.id = ordered.id;

ALTER TABLE professors ALTER COLUMN priority SET NOT NULL;
ALTER TABLE professors ADD CONSTRAINT ck_professors_positive_priority CHECK (priority > 0);
CREATE UNIQUE INDEX uk_professors_active_priority ON professors (priority) WHERE deleted_at IS NULL;
