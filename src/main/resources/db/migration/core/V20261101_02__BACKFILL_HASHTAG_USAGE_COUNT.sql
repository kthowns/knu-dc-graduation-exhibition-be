-- Count visible active project links. Preserve row IDs and audit timestamps.
LOCK TABLE hashtags IN SHARE ROW EXCLUSIVE MODE;

UPDATE hashtags h
SET usage_count = CASE WHEN h.deleted_at IS NULL THEN (
    SELECT count(*)
    FROM project_hashtags ph
    JOIN projects p ON p.id = ph.project_id
    JOIN designers d ON d.id = p.designer_id
    WHERE ph.hashtag_id = h.id AND ph.deleted_at IS NULL
      AND p.deleted_at IS NULL AND d.deleted_at IS NULL
) ELSE 0 END;
