CREATE TABLE cinema_articles (
    id UUID PRIMARY KEY,
    category VARCHAR(12) NOT NULL CHECK (category IN ('BLOG', 'REVIEW', 'NEWS')),
    title VARCHAR(180) NOT NULL CHECK (length(btrim(title)) > 0),
    summary VARCHAR(320) NOT NULL CHECK (length(btrim(summary)) > 0),
    body VARCHAR(20000) NOT NULL CHECK (length(btrim(body)) > 0),
    cover_url VARCHAR(2048),
    published_at TIMESTAMPTZ,
    version INTEGER NOT NULL DEFAULT 0 CHECK (version >= 0),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_cinema_articles_published ON cinema_articles (published_at DESC, id DESC)
    WHERE published_at IS NOT NULL;
CREATE INDEX idx_cinema_articles_category ON cinema_articles (category, published_at DESC, id DESC)
    WHERE published_at IS NOT NULL;
CREATE INDEX idx_cinema_articles_updated ON cinema_articles (updated_at DESC, id DESC);
