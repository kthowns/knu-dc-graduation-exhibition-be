CREATE TABLE common_images (
    id uuid PRIMARY KEY,
    name varchar(255) NOT NULL,
    url text NOT NULL,
    type varchar(255) NOT NULL,
    priority integer NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz,
    deleted_at timestamptz,
    created_by uuid NOT NULL,
    updated_by uuid,
    deleted_by uuid,
    CONSTRAINT ck_common_images_name_not_blank
        CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_common_images_url_not_blank
        CHECK (length(btrim(url)) > 0),
    CONSTRAINT ck_common_images_type_not_blank
        CHECK (length(btrim(type)) > 0)
);

CREATE UNIQUE INDEX uk_common_images_type_priority
    ON common_images (type, priority)
    WHERE deleted_at IS NULL;
