CREATE TABLE uploaded_files (
    id uuid PRIMARY KEY,
    url varchar(255) NOT NULL,
    size_bytes bigint NOT NULL CHECK (size_bytes > 0),
    content_type varchar(64) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    created_by uuid NOT NULL,
    updated_by uuid,
    deleted_by uuid
);
