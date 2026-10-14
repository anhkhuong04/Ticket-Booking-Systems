ALTER TABLE cinema_staff ADD COLUMN version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0);
