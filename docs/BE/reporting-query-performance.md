# Reporting query measurements — 2026-10-13

`ReportingPerformanceIT` seeds PostgreSQL 17 Testcontainers with 20 cinemas, 20 showtimes, 20 vouchers, 20,000 bookings/items, 20,000 SUCCESS payments and 20,000 completed refunds. It runs ANALYZE, then EXPLAIN (ANALYZE, BUFFERS) for the same 500-row booking-fact cursor before/after each V27 index. DROP/CREATE is inside a test-owner transaction that rolls back; no production index is removed.

```sql
SELECT b.id, b.showtime_id, b.voucher_id, b.discount_amount,
       b.status, b.payment_deadline,
       (SELECT count(*) FROM booking_items item WHERE item.booking_id=b.id) AS seats
FROM bookings b
WHERE b.showtime_id = :showtime_id AND b.id > :cursor
ORDER BY b.id LIMIT 500;
-- Voucher version uses b.voucher_id = :voucher_id in the same predicate.
```

| Cursor | Before | After V27 | Execution time before → after |
| --- | --- | --- | --- |
| Showtime | Bitmap Index Scan on existing `(showtime_id,status)`; 1,000 candidates, 500 removed by ID filter; 620 heap blocks | Bitmap Index Scan on `(showtime_id,id)`; 500 candidates, 399 heap blocks | 1.779 ms → 1.657 ms |
| Voucher | Seq Scan over 20,000 bookings; 19,500 removed by filter | Bitmap Index Scan on partial `(voucher_id,id)`; 500 candidates, 399 heap blocks | 3.081 ms → 1.817 ms |

Both plans still sort the 500 result IDs; the new indexes reduce candidate work. Item count uses the existing booking_items booking index. V27 adds only these two measured booking indexes. Existing payment SUCCESS uniqueness and V21 payment/refund indexes remain in use.

The same test requests a one-row CINEMA page and verifies 20 dimensions, 20,000 paid bookings/seats and gross/refund totals of 2,000,000,000 VND each. This verifies totals cover the complete filter, independently of the returned page. `ReportingSnapshotIT` commits a refund between source-port reads and verifies the first response keeps its original snapshot; the next request sees the refund.

Timings are observations from a synthetic local fixture and cache state, not production latency guarantees. Tests assert data and index access, not a timing threshold. Application aggregation keeps bounded batches/page storage; deployment profiling should include actual history size, concurrent requests and database statistics.
