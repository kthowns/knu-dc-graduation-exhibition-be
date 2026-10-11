ALTER TABLE users DROP CONSTRAINT uk_users_username;
CREATE UNIQUE INDEX uk_users_username ON users(username) WHERE deleted_at IS NULL;
CREATE UNIQUE INDEX uk_users_designer_id ON users(designer_id)
    WHERE deleted_at IS NULL AND role = 'DESIGNER';
