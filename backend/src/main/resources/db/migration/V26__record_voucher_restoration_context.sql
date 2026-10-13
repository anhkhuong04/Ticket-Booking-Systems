ALTER TABLE voucher_redemptions
    ADD COLUMN restoration_reason VARCHAR(32),
    ADD COLUMN cinema_id UUID REFERENCES cinemas(id) ON DELETE RESTRICT,
    ADD CONSTRAINT chk_voucher_restoration_reason CHECK (
        restoration_reason IS NULL OR restoration_reason IN ('REFUND_REQUESTED','SHOWTIME_CANCELLED','BOOKING_EXPIRED')),
    ADD CONSTRAINT chk_voucher_restoration_marker CHECK(restored_at IS NOT NULL OR restoration_reason IS NULL);
