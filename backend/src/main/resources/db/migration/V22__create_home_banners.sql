CREATE TABLE home_banners (
    id UUID PRIMARY KEY,
    movie_id UUID NOT NULL REFERENCES movies(id) ON DELETE RESTRICT,
    image_url VARCHAR(2048) NOT NULL,
    media_type VARCHAR(16) NOT NULL CHECK (media_type IN ('IMAGE', 'VIDEO')),
    status VARCHAR(16) NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED')),
    sort_order INTEGER NOT NULL CHECK (sort_order >= 0),
    starts_at TIMESTAMPTZ,
    ends_at TIMESTAMPTZ,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_home_banners_dates CHECK (starts_at IS NULL OR ends_at IS NULL OR starts_at < ends_at)
);

CREATE INDEX idx_home_banners_public ON home_banners(status, sort_order, starts_at, ends_at);
CREATE INDEX idx_home_banners_movie ON home_banners(movie_id);
