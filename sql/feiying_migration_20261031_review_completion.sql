-- Durable evidence of completed participation, independent of later refunds.
CREATE TABLE IF NOT EXISTS fy_trip_completed_booking (
  booking_id BIGINT NOT NULL PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  member_id BIGINT NOT NULL,
  recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_completed_trip (trip_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Only backfill bookings still demonstrably completed. Do not infer attendance
-- from a refund, payment, or a route having ended.
INSERT IGNORE INTO fy_trip_completed_booking (booking_id,trip_id,member_id)
SELECT b.id,b.trip_id,b.member_id FROM fy_trip_booking b
JOIN fy_trip t ON t.id=b.trip_id
WHERE b.status='COMPLETED' AND t.status='COMPLETED';
