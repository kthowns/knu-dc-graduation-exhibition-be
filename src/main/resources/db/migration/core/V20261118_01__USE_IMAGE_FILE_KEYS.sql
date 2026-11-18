UPDATE designer_icons
SET url = substr(url, length('/api/images/') + 1)
WHERE url LIKE '/api/images/%' AND length(url) > length('/api/images/');

UPDATE project_files
SET url = substr(url, length('/api/images/') + 1)
WHERE url LIKE '/api/images/%' AND length(url) > length('/api/images/');

UPDATE projects
SET thumbnail_url = substr(thumbnail_url, length('/api/images/') + 1)
WHERE thumbnail_url LIKE '/api/images/%' AND length(thumbnail_url) > length('/api/images/');

UPDATE projects
SET booth_image_url = substr(booth_image_url, length('/api/images/') + 1)
WHERE booth_image_url LIKE '/api/images/%' AND length(booth_image_url) > length('/api/images/');

UPDATE professors
SET profile_image_url = substr(profile_image_url, length('/api/images/') + 1)
WHERE profile_image_url LIKE '/api/images/%' AND length(profile_image_url) > length('/api/images/');

UPDATE uploaded_files
SET url = substr(url, length('/api/images/') + 1)
WHERE url LIKE '/api/images/%' AND length(url) > length('/api/images/');

UPDATE common_images
SET url = substr(url, length('/api/images/') + 1)
WHERE url LIKE '/api/images/%' AND length(url) > length('/api/images/');
