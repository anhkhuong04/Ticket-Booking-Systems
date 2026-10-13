CREATE INDEX idx_bookings_reporting_showtime_cursor ON bookings(showtime_id,id);
CREATE INDEX idx_bookings_reporting_voucher_cursor ON bookings(voucher_id,id) WHERE voucher_id IS NOT NULL;
