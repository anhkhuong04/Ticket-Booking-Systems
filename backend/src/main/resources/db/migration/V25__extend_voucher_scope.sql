ALTER TABLE vouchers ADD COLUMN version BIGINT NOT NULL DEFAULT 0 CHECK(version>=0);
CREATE TABLE voucher_movies (
    voucher_id UUID NOT NULL REFERENCES vouchers(id) ON DELETE RESTRICT,
    movie_id UUID NOT NULL REFERENCES movies(id) ON DELETE RESTRICT,
    PRIMARY KEY(voucher_id,movie_id)
);
CREATE TABLE voucher_cinemas (
    voucher_id UUID NOT NULL REFERENCES vouchers(id) ON DELETE RESTRICT,
    cinema_id UUID NOT NULL REFERENCES cinemas(id) ON DELETE RESTRICT,
    PRIMARY KEY(voucher_id,cinema_id)
);
