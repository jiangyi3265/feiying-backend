-- Requires the 20260923 operations and 20260924 scope migrations.
-- Apply before deploying. Existing bookings retain their rule snapshots.
CREATE TABLE IF NOT EXISTS fy_discover_content (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, kind VARCHAR(20) NOT NULL,
 title VARCHAR(100) NOT NULL, image VARCHAR(500) NOT NULL, activity_id BIGINT NOT NULL,
 order_num INT NOT NULL DEFAULT 0, enabled BOOLEAN NOT NULL DEFAULT FALSE,
 KEY ix_discovery(enabled,order_num)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_invite_visit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, referrer_id BIGINT NOT NULL, visitor_id BIGINT NOT NULL,
 store_id BIGINT NOT NULL DEFAULT 0, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 last_visit_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_invitation(referrer_id,visitor_id,store_id), KEY ix_invitee(visitor_id,last_visit_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_share_click (
 share_id BIGINT NOT NULL, visitor_id BIGINT NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY(share_id,visitor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_cancel_request (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, booking_id BIGINT NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 reason VARCHAR(500) NOT NULL, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
DROP PROCEDURE IF EXISTS fy_remaining_scope_20260926;
DELIMITER $$
CREATE PROCEDURE fy_remaining_scope_20260926()
BEGIN
 IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_vehicle_recommend' AND column_name='model_keywords') THEN
  ALTER TABLE fy_vehicle_recommend ADD COLUMN model_keywords VARCHAR(500) NULL;
 END IF;
 IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_vehicle_recommend' AND column_name='required_configs') THEN
  ALTER TABLE fy_vehicle_recommend ADD COLUMN required_configs VARCHAR(500) NULL;
 END IF;
 IF NOT EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_vehicle_recommend' AND column_name='missing_configs') THEN
  ALTER TABLE fy_vehicle_recommend ADD COLUMN missing_configs VARCHAR(500) NULL;
 END IF;
END$$
DELIMITER ;
CALL fy_remaining_scope_20260926();
DROP PROCEDURE fy_remaining_scope_20260926;
