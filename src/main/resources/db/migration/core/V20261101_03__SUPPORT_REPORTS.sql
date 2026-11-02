CREATE TABLE support_reports (
    id uuid PRIMARY KEY,
    content text NOT NULL,
    checked boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz,
    deleted_at timestamptz,
    created_by uuid NOT NULL,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT ck_support_reports_content_length CHECK (char_length(content) BETWEEN 1 AND 5000)
);

CREATE INDEX idx_support_reports_checked_created
    ON support_reports (checked, created_at DESC, id DESC)
    WHERE deleted_at IS NULL;
