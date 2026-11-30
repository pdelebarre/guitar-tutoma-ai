-- Tutorials whose metadata was extracted before jobs existed: mark it as available,
-- so clients can rely on metadata_status instead of probing the metadata endpoint.
UPDATE tutorial SET metadata_status = 'READY'
WHERE metadata_status = 'NONE'
  AND id IN (SELECT tutorial_id FROM tutorial_metadata);
