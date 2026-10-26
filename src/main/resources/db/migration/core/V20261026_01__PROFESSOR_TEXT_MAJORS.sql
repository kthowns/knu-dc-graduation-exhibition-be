-- Preserve unassigned legacy majors as NULL, including soft-deleted rows.
ALTER TABLE professors ADD COLUMN primary_major varchar(64);
ALTER TABLE professors ADD COLUMN secondary_major varchar(64);

UPDATE professors SET primary_major = CASE major_type
    WHEN 'VISUAL' THEN '시각디자인'
    WHEN 'INDUSTRY' THEN '산업디자인'
    WHEN 'DS' THEN 'DS'
    ELSE major_type
END;

ALTER TABLE professors DROP CONSTRAINT ck_professors_major_type;
ALTER TABLE professors DROP COLUMN major_type;
