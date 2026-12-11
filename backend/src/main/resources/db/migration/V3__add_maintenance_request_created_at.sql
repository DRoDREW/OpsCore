ALTER TABLE eomp.maintenance_requests
    ADD COLUMN created_at timestamptz;

UPDATE eomp.maintenance_requests
SET created_at = submitted_at
WHERE created_at IS NULL;

ALTER TABLE eomp.maintenance_requests
    ALTER COLUMN created_at SET DEFAULT now();

ALTER TABLE eomp.maintenance_requests
    ALTER COLUMN created_at SET NOT NULL;
