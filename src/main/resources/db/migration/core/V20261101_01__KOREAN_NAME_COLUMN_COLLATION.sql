-- Keep existing data and varchar lengths; make ordinary ORDER BY use a stable
-- UTF-8 byte order (가나다 for precomposed Hangul), independent of the DB locale.
-- PostgreSQL rebuilds dependent indexes as part of ALTER COLUMN TYPE.
ALTER TABLE designers ALTER COLUMN name TYPE varchar(255) COLLATE "C";
ALTER TABLE projects ALTER COLUMN title TYPE varchar(255) COLLATE "C";
ALTER TABLE hashtags ALTER COLUMN name TYPE varchar(255) COLLATE "C";
ALTER TABLE committees ALTER COLUMN name TYPE varchar(255) COLLATE "C";
ALTER TABLE professors ALTER COLUMN name TYPE varchar(255) COLLATE "C";
ALTER TABLE committee_teams ALTER COLUMN name TYPE varchar(255) COLLATE "C";

ANALYZE designers (name);
ANALYZE projects (title);
ANALYZE hashtags (name);
ANALYZE committees (name);
ANALYZE professors (name);
ANALYZE committee_teams (name);
