CREATE TABLE common_image_priorities (
    type varchar(255) PRIMARY KEY,
    last_priority integer NOT NULL
);

INSERT INTO common_image_priorities (type, last_priority)
SELECT type, max(priority) FROM common_images GROUP BY type;

ALTER TABLE common_images ADD COLUMN version bigint NOT NULL DEFAULT 0;
