-- Rewrite local image URLs, including soft-deleted records and upload audits.
-- Absolute external URLs and URLs already using /api/images/ remain unchanged.
UPDATE designer_icons
SET url = '/api' || url
WHERE url LIKE '/images/%';

UPDATE project_files
SET url = '/api' || url
WHERE url LIKE '/images/%';

UPDATE projects
SET thumbnail_url = '/api' || thumbnail_url
WHERE thumbnail_url LIKE '/images/%';

UPDATE professors
SET profile_image_url = '/api' || profile_image_url
WHERE profile_image_url LIKE '/images/%';

UPDATE uploaded_files
SET url = '/api' || url
WHERE url LIKE '/images/%';
