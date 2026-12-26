BEGIN;

ALTER TABLE rooms ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true;

UPDATE rooms SET name = btrim(name) WHERE name <> btrim(name);

ALTER TABLE rooms ADD CONSTRAINT uk_room_building_name UNIQUE (building_id, name);

COMMIT;
