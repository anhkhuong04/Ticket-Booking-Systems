ALTER TABLE home_banners ALTER COLUMN movie_id DROP NOT NULL;
ALTER TABLE home_banners ADD COLUMN alt_text VARCHAR(255);
ALTER TABLE home_banners ADD CONSTRAINT chk_home_banners_video_movie
    CHECK (media_type = 'IMAGE' OR movie_id IS NOT NULL);
ALTER TABLE home_banners ADD CONSTRAINT chk_home_banners_standalone_alt
    CHECK (movie_id IS NOT NULL OR (alt_text IS NOT NULL AND btrim(alt_text) <> ''));
