ALTER TABLE projects ADD COLUMN thumbnail_url varchar(255);
ALTER TABLE designers ADD COLUMN english_name varchar(64) NOT NULL DEFAULT '';
ALTER TABLE users ADD COLUMN designer_id uuid REFERENCES designers(id);
CREATE INDEX idx_users_designer_id ON users(designer_id);
