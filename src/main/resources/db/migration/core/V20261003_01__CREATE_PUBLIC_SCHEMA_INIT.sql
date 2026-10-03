-- ==========================================
-- 1. 독립 테이블 (외래키가 없는 테이블) 생성
-- ==========================================

CREATE TABLE designers
(
    id          uuid PRIMARY KEY,
    name        varchar(255) NOT NULL,
    description text         NOT NULL,
    major_type  varchar(255) NOT NULL,
    views       int          NOT NULL DEFAULT 0,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid,
    CONSTRAINT uk_designers_name_major_type UNIQUE (name, major_type)
);

CREATE TABLE hashtags
(
    id          uuid PRIMARY KEY,
    name        varchar(255) NOT NULL,
    usage_count int          NOT NULL DEFAULT 0,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid,
    CONSTRAINT uk_hashtags_name UNIQUE (name)
);

CREATE TABLE professors
(
    id          uuid PRIMARY KEY,
    name        varchar(255) NOT NULL,
    campus      varchar(255) NOT NULL,
    lab_address varchar(255) NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid
);

CREATE TABLE guestbooks
(
    id          uuid PRIMARY KEY,
    author_name varchar(255) NOT NULL,
    content     text         NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid
);

CREATE TABLE committee_teams
(
    id         uuid PRIMARY KEY,
    name       varchar(255) NOT NULL,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    created_by uuid,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT uk_committee_teams_name UNIQUE (name)
);

CREATE TABLE committees
(
    id                uuid PRIMARY KEY,
    committee_team_id uuid         NOT NULL,
    name              varchar(255) NOT NULL,
    type              varchar(255) NOT NULL,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    updated_at        timestamptz  NOT NULL DEFAULT now(),
    deleted_at        timestamptz,
    created_by        uuid,
    updated_by        uuid,
    deleted_by        uuid,
    CONSTRAINT fk_committees_committee_team_id FOREIGN KEY (committee_team_id) REFERENCES committee_teams (id),
    CONSTRAINT uk_committees_committee_team_id_name UNIQUE (committee_team_id, name)
);


CREATE TABLE admin_keys
(
    id         uuid PRIMARY KEY,
    name       varchar(255) NOT NULL,
    key        varchar(255) NOT NULL,
    expired_at timestamptz  NOT NULL DEFAULT now(),
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    created_by uuid,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT uk_admin_keys_key UNIQUE (key),
    CONSTRAINT uk_admin_keys_name UNIQUE (name)
);

-- ==========================================
-- 2. 1차 종속 테이블 (독립 테이블을 참조) 생성
-- ==========================================

CREATE TABLE designer_contacts
(
    id          uuid PRIMARY KEY,
    designer_id uuid         NOT NULL,
    type        varchar(255) NOT NULL,
    content     varchar(255) NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid,
    CONSTRAINT fk_designer_contacts_designer_id FOREIGN KEY (designer_id) REFERENCES designers (id)
);

CREATE TABLE designer_icons
(
    id          uuid PRIMARY KEY,
    designer_id uuid         NOT NULL,
    url         varchar(255) NOT NULL,
    type        varchar(255) NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid,
    CONSTRAINT fk_designer_icons_designer_id FOREIGN KEY (designer_id) REFERENCES designers (id)
);

CREATE TABLE projects
(
    id          uuid PRIMARY KEY,
    designer_id uuid         NOT NULL,
    title       varchar(255) NOT NULL,
    type        varchar(255) NOT NULL,
    content     text         NOT NULL,
    views       bigint       NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    updated_at  timestamptz  NOT NULL DEFAULT now(),
    deleted_at  timestamptz,
    created_by  uuid,
    updated_by  uuid,
    deleted_by  uuid,
    CONSTRAINT fk_projects_designer_id FOREIGN KEY (designer_id) REFERENCES designers (id),
    CONSTRAINT uk_projects_title UNIQUE (title)
);

CREATE TABLE professor_contacts
(
    id           uuid PRIMARY KEY,
    professor_id uuid         NOT NULL,
    type         varchar(255) NOT NULL,
    value        varchar(255) NOT NULL,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    updated_at   timestamptz  NOT NULL DEFAULT now(),
    deleted_at   timestamptz,
    created_by   uuid,
    updated_by   uuid,
    deleted_by   uuid,
    CONSTRAINT fk_professor_contacts_professor_id FOREIGN KEY (professor_id) REFERENCES professors (id)
);

-- ==========================================
-- 3. 2차 종속 테이블 (프로젝트 등을 참조) 생성
-- ==========================================

CREATE TABLE project_hashtags
(
    id         uuid PRIMARY KEY,
    project_id uuid        NOT NULL,
    hashtag_id uuid        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    created_by uuid,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT fk_project_hashtags_project_id FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT fk_project_hashtags_hashtag_id FOREIGN KEY (hashtag_id) REFERENCES hashtags (id),
    CONSTRAINT uk_project_hashtags_project_id_hashtag_id UNIQUE (hashtag_id, project_id)
);

CREATE TABLE project_files
(
    id         uuid PRIMARY KEY,
    project_id uuid         NOT NULL,
    file_type  varchar(255) NOT NULL,
    priority   integer      NOT NULL DEFAULT 0,
    url        varchar(255) NOT NULL,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    created_by uuid,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT fk_project_files_project_id FOREIGN KEY (project_id) REFERENCES projects (id),
    CONSTRAINT uk_project_files_project_id_priority UNIQUE (project_id, priority),
    CONSTRAINT uk_project_files_project_id_url UNIQUE (project_id, url)
);