ALTER TABLE designers DROP CONSTRAINT uk_designers_name_major_type;

CREATE UNIQUE INDEX uk_designers_name_major_type
    ON designers (name, major_type)
    WHERE deleted_at IS NULL;
