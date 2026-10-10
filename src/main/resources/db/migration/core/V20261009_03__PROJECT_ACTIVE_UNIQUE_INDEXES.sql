ALTER TABLE projects DROP CONSTRAINT uk_projects_title;
ALTER TABLE project_files DROP CONSTRAINT uk_project_files_project_id_priority;
ALTER TABLE project_files DROP CONSTRAINT uk_project_files_project_id_url;
ALTER TABLE project_hashtags DROP CONSTRAINT uk_project_hashtags_project_id_hashtag_id;
ALTER TABLE hashtags DROP CONSTRAINT uk_hashtags_name;

CREATE UNIQUE INDEX uk_projects_title ON projects (title) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_project_files_project_id_priority ON project_files (project_id, priority) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_project_files_project_id_url ON project_files (project_id, url) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_project_hashtags_project_id_hashtag_id ON project_hashtags (project_id, hashtag_id) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_hashtags_name ON hashtags (name) WHERE deleted_at IS NULL;
