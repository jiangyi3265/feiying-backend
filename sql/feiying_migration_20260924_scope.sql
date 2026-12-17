-- 增量迁移：终版批注，保留全部现有业务数据。
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS fy_shop_cart(member_id BIGINT NOT NULL,product_id BIGINT NOT NULL,quantity INT NOT NULL,update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,PRIMARY KEY(member_id,product_id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_trip' AND column_name='rules_json');
SET @ddl=IF(@present=0,'ALTER TABLE fy_trip ADD COLUMN rules_json MEDIUMTEXT NULL','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_trip' AND column_name='accepted_at');
SET @ddl=IF(@present=0,'ALTER TABLE fy_trip ADD COLUMN accepted_at DATETIME NULL','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_trip_booking' AND column_name='rules_snapshot');
SET @ddl=IF(@present=0,'ALTER TABLE fy_trip_booking ADD COLUMN rules_snapshot MEDIUMTEXT NULL','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_trip_booking' AND column_name='refund_fee_cents');
SET @ddl=IF(@present=0,'ALTER TABLE fy_trip_booking ADD COLUMN refund_fee_cents BIGINT NOT NULL DEFAULT 0','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS fy_trip_refund_request (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, booking_id BIGINT NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 amount_cents BIGINT NOT NULL, fee_cents BIGINT NOT NULL, reason VARCHAR(500) NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'PENDING', review_reason VARCHAR(500), due_at DATETIME NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, reviewed_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_completion (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, trip_id BIGINT NOT NULL UNIQUE, leader_id BIGINT NOT NULL,
 location_name VARCHAR(200) NOT NULL, latitude DECIMAL(10,7) NOT NULL, longitude DECIMAL(10,7) NOT NULL,
 photos_json TEXT NOT NULL, note VARCHAR(1000), status VARCHAR(24) NOT NULL DEFAULT 'PENDING', reason VARCHAR(500),
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, reviewed_at DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_reward_task (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, event_key VARCHAR(120) NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 booking_id BIGINT NOT NULL, kind VARCHAR(24) NOT NULL, amount_cents BIGINT NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'PENDING', due_at DATETIME NOT NULL, reason VARCHAR(500),
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, paid_at DATETIME,
 KEY ix_reward_due(status,due_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_leader_trip_draft (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, member_id BIGINT NOT NULL, activity_id BIGINT NOT NULL,
 content_json MEDIUMTEXT NOT NULL, status VARCHAR(24) NOT NULL DEFAULT 'PENDING', reason VARCHAR(500),
 trip_id BIGINT, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_community_post (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, member_id BIGINT NOT NULL, request_id VARCHAR(64) NOT NULL,
 parent_id BIGINT, content VARCHAR(2000) NOT NULL, photos_json TEXT NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'PENDING', reason VARCHAR(500), create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_community_request(member_id,request_id), KEY ix_community_parent(parent_id,status,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO fy_operations_config VALUES ('withdrawMinimumCents','1');
INSERT IGNORE INTO fy_operations_config VALUES ('withdrawProcessingHours','48');

SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member_plan' AND column_name='shop_product_ids');
SET @ddl=IF(@present=0,'ALTER TABLE fy_member_plan ADD COLUMN shop_product_ids VARCHAR(1000) NOT NULL DEFAULT ''''','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member_plan' AND column_name='shop_discount_bps');
SET @ddl=IF(@present=0,'ALTER TABLE fy_member_plan ADD COLUMN shop_discount_bps INT NOT NULL DEFAULT 10000','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member_plan' AND column_name='gift_text');
SET @ddl=IF(@present=0,'ALTER TABLE fy_member_plan ADD COLUMN gift_text VARCHAR(2000) NOT NULL DEFAULT ''''','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS fy_shop_offer(id BIGINT PRIMARY KEY AUTO_INCREMENT,product_id BIGINT NOT NULL,name VARCHAR(100) NOT NULL,price_cents BIGINT NOT NULL,starts_at DATETIME NOT NULL,ends_at DATETIME NOT NULL,enabled BOOLEAN NOT NULL DEFAULT FALSE,INDEX(enabled,starts_at,ends_at)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_shop_subscription(member_id BIGINT PRIMARY KEY,enabled BOOLEAN NOT NULL DEFAULT FALSE) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_member_gift(id BIGINT PRIMARY KEY AUTO_INCREMENT,member_id BIGINT NOT NULL,plan_id BIGINT NOT NULL,gift_text VARCHAR(2000) NOT NULL,recipient VARCHAR(60) NOT NULL,phone VARCHAR(20) NOT NULL,address VARCHAR(500) NOT NULL,status VARCHAR(24) NOT NULL DEFAULT 'PENDING',remark VARCHAR(500),create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,UNIQUE(member_id,plan_id)) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO fy_business_payment(payment_no,member_id,kind,business_id,amount_cents,expires_at) SELECT concat('SP',order_no),member_id,'SHOP',order_id,total_cents,expire_time FROM fy_shop_order WHERE order_status='UNPAID';

SET @present=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_community_post' AND column_name='activity_id');
SET @ddl=IF(@present=0,'ALTER TABLE fy_community_post ADD COLUMN activity_id BIGINT NULL','SELECT 1');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
