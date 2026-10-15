ALTER TABLE professors ADD COLUMN major_type varchar(16);
ALTER TABLE professors ADD CONSTRAINT ck_professors_major_type
    CHECK (major_type IN ('VISUAL', 'INDUSTRY', 'DS'));
