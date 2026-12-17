-- 增量迁移，可重复执行；不覆盖已有活动、会员、车辆、报名。
SET NAMES utf8mb4;
-- Use generated menu IDs and permission uniqueness; never replace an existing menu tree.
INSERT INTO sys_menu(menu_name,parent_id,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon,create_by,create_time)
SELECT '团期与会员运营',0,5,'trip-operations','feiying/operations/index',1,0,'C','0','0','feiying:operations:manage','date-range','migration',NOW()
WHERE NOT EXISTS(SELECT 1 FROM sys_menu WHERE perms='feiying:operations:manage');
INSERT INTO sys_menu(menu_name,parent_id,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon,create_by,create_time)
SELECT '保险资料',0,6,'trip-insurance','feiying/operations/insurance',1,0,'C','0','0','feiying:operations:insurance','form','migration',NOW()
WHERE NOT EXISTS(SELECT 1 FROM sys_menu WHERE perms='feiying:operations:insurance');
INSERT INTO sys_menu(menu_name,parent_id,order_num,path,component,is_frame,is_cache,menu_type,visible,status,perms,icon,create_by,create_time)
SELECT '客服对接',0,7,'trip-customer','feiying/operations/customer',1,0,'C','0','0','feiying:operations:customer','peoples','migration',NOW()
WHERE NOT EXISTS(SELECT 1 FROM sys_menu WHERE perms='feiying:operations:customer');
CREATE TABLE IF NOT EXISTS fy_trip (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, activity_id BIGINT NOT NULL, leader_id BIGINT NOT NULL,
 start_at DATETIME NOT NULL, end_at DATETIME NOT NULL, deadline DATETIME NOT NULL,
 min_people INT NOT NULL, capacity INT NOT NULL, drive_cents BIGINT NOT NULL, ride_cents BIGINT NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'OPEN', manual_allowed BOOLEAN NOT NULL DEFAULT FALSE,
 settlement_bps INT NOT NULL DEFAULT 0, advance_limit_cents BIGINT NOT NULL DEFAULT 0,
 review_reward_cents BIGINT NOT NULL DEFAULT 0, referral_coupon_cents BIGINT NOT NULL DEFAULT 0,
 referral_cash_cents BIGINT NOT NULL DEFAULT 0, coupon_days INT NOT NULL DEFAULT 30,
 contract_text TEXT, contract_file VARCHAR(80), support_json MEDIUMTEXT, formed_at DATETIME, formed_by VARCHAR(100),
 version INT NOT NULL DEFAULT 0, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY ix_trip_activity(activity_id,status), KEY ix_trip_leader(leader_id,status), KEY ix_trip_deadline(status,deadline),
 CHECK(min_people>0 AND capacity>=min_people), CHECK(drive_cents>=0 AND ride_cents>=0),
 CHECK(settlement_bps BETWEEN 0 AND 10000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_leader (
 member_id BIGINT PRIMARY KEY, name VARCHAR(50) NOT NULL, age INT NOT NULL,
 experience VARCHAR(1000) NOT NULL, rescue_experience VARCHAR(1000) NOT NULL,
 license_file VARCHAR(80) NOT NULL, status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
 reason VARCHAR(500), agreement_version VARCHAR(64), agreement_at DATETIME,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_private_file (
 id VARCHAR(80) PRIMARY KEY, member_id BIGINT NOT NULL, filename VARCHAR(100) NOT NULL,
 media_type VARCHAR(50) NOT NULL, storage_path VARCHAR(255) NOT NULL, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_proposal (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, member_id BIGINT NOT NULL, title VARCHAR(100) NOT NULL,
 content_json MEDIUMTEXT NOT NULL, status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
 activity_id BIGINT, reason VARCHAR(500), version INT NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_booking (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, booking_no VARCHAR(40) NOT NULL UNIQUE, request_id VARCHAR(64) NOT NULL,
 member_id BIGINT NOT NULL, trip_id BIGINT NOT NULL, vehicle_id BIGINT, mode VARCHAR(16) NOT NULL,
 contact_name VARCHAR(50) NOT NULL, phone VARCHAR(20) NOT NULL, people INT NOT NULL,
 roster_cipher MEDIUMTEXT NOT NULL, unit_cents BIGINT NOT NULL, gross_cents BIGINT NOT NULL,
 discount_cents BIGINT NOT NULL DEFAULT 0, total_cents BIGINT NOT NULL,
 coupon_id BIGINT, referrer_id BIGINT, status VARCHAR(24) NOT NULL DEFAULT 'UNPAID',
 active_key VARCHAR(120) UNIQUE, expires_at DATETIME NOT NULL, version INT NOT NULL DEFAULT 0,
 contract_snapshot MEDIUMTEXT, contract_file VARCHAR(80), contract_hash VARCHAR(64), acknowledged_at DATETIME,
 signature_status VARCHAR(24) NOT NULL DEFAULT 'NONE', signature_id VARCHAR(100), signed_url VARCHAR(2048),
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_booking_request(member_id,request_id), KEY ix_booking_trip(trip_id,status), KEY ix_booking_member(member_id,id),
 CHECK(people BETWEEN 1 AND 8), CHECK(total_cents>=0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_business_payment (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, payment_no VARCHAR(40) NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 kind VARCHAR(24) NOT NULL, business_id BIGINT NOT NULL, amount_cents BIGINT NOT NULL,
 status VARCHAR(24) NOT NULL DEFAULT 'UNPAID', transaction_id VARCHAR(100) UNIQUE,
 prepay_id VARCHAR(100), expires_at DATETIME NOT NULL, paid_at DATETIME,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE KEY uq_payment_business(kind,business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_business_refund (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, refund_no VARCHAR(40) NOT NULL UNIQUE, payment_id BIGINT NOT NULL UNIQUE,
 amount_cents BIGINT NOT NULL, status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
 reason VARCHAR(200) NOT NULL, channel_id VARCHAR(100), error_message VARCHAR(500),
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_review (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, booking_id BIGINT NOT NULL UNIQUE, trip_id BIGINT NOT NULL,
 member_id BIGINT NOT NULL, leader_id BIGINT NOT NULL, experience_score INT NOT NULL,
 service_score INT NOT NULL, skill_score INT NOT NULL, content VARCHAR(1000) NOT NULL,
 visible BOOLEAN NOT NULL DEFAULT TRUE, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CHECK(experience_score BETWEEN 1 AND 5 AND service_score BETWEEN 1 AND 5 AND skill_score BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_member_plan (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(60) NOT NULL, price_cents BIGINT NOT NULL,
 valid_days INT NOT NULL DEFAULT 365, lifetime BOOLEAN NOT NULL DEFAULT FALSE,
 rank_no INT NOT NULL DEFAULT 1, consumption_cents BIGINT NOT NULL DEFAULT 0,
 discount_bps INT NOT NULL DEFAULT 10000, activity_ids VARCHAR(1000) NOT NULL DEFAULT '',
 benefits VARCHAR(4000) NOT NULL DEFAULT '', enabled BOOLEAN NOT NULL DEFAULT FALSE,
 CHECK(price_cents>=0), CHECK(discount_bps BETWEEN 1 AND 10000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_member_purchase (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, member_id BIGINT NOT NULL, plan_id BIGINT NOT NULL,
 request_id VARCHAR(64) NOT NULL, price_cents BIGINT NOT NULL, valid_days INT NOT NULL,
 lifetime BOOLEAN NOT NULL, status VARCHAR(24) NOT NULL DEFAULT 'UNPAID',
 expires_at DATETIME, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_purchase_request(member_id,request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_member_coupon (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, member_id BIGINT NOT NULL, source_booking_id BIGINT NOT NULL UNIQUE,
 amount_cents BIGINT NOT NULL, cash_cents BIGINT NOT NULL DEFAULT 0,
 status VARCHAR(24) NOT NULL DEFAULT 'AVAILABLE', booking_id BIGINT, expires_at DATETIME NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, KEY ix_coupon_member(member_id,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_wallet_ledger (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, event_key VARCHAR(120) NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 delta_cents BIGINT NOT NULL, kind VARCHAR(32) NOT NULL, business_id BIGINT NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, KEY ix_ledger_member(member_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_settlement (
 trip_id BIGINT PRIMARY KEY, member_id BIGINT NOT NULL, gross_cents BIGINT NOT NULL,
 platform_cents BIGINT NOT NULL, advance_cents BIGINT NOT NULL, net_cents BIGINT NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_business_payout (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, bill_no VARCHAR(40) NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 request_id VARCHAR(64) NOT NULL, kind VARCHAR(24) NOT NULL, trip_id BIGINT, amount_cents BIGINT NOT NULL,
 status VARCHAR(32) NOT NULL DEFAULT 'PENDING', reason VARCHAR(500), channel_id VARCHAR(100),
 package_info TEXT, error_message VARCHAR(500), create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_payout_request(member_id,request_id), KEY ix_payout_trip(trip_id,kind,status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_member_notice (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, event_key VARCHAR(120) NOT NULL UNIQUE, member_id BIGINT NOT NULL,
 kind VARCHAR(32) NOT NULL, title VARCHAR(100) NOT NULL, body VARCHAR(500) NOT NULL, page VARCHAR(255) NOT NULL,
 read_at DATETIME, push_status VARCHAR(24) NOT NULL DEFAULT 'PENDING', attempts INT NOT NULL DEFAULT 0,
 error_message VARCHAR(500), create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY ix_notice_member(member_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_share_visit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, referrer_id BIGINT NOT NULL, visitor_id BIGINT NOT NULL,
 activity_id BIGINT NOT NULL, create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uq_share_visit(referrer_id,visitor_id,activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_trip_access (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, user_id BIGINT NOT NULL, trip_id BIGINT NOT NULL,
 scope VARCHAR(24) NOT NULL, UNIQUE KEY uq_trip_access(user_id,trip_id,scope)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_partner_store (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(100) NOT NULL, address VARCHAR(500) NOT NULL,
 phone VARCHAR(30), city VARCHAR(100), benefits VARCHAR(3000),
 enabled BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_operations_config (
 config_key VARCHAR(80) PRIMARY KEY, config_value MEDIUMTEXT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_operations_audit (
 id BIGINT PRIMARY KEY AUTO_INCREMENT, actor VARCHAR(100) NOT NULL, action VARCHAR(80) NOT NULL,
 business_id BIGINT, detail VARCHAR(1000), create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT IGNORE INTO fy_operations_config VALUES ('leaderAgreement','请由管理员配置领队协议后开放申请。');
INSERT IGNORE INTO fy_operations_config VALUES ('leaderAgreementVersion','unconfigured');

CREATE TABLE IF NOT EXISTS fy_share_event (
 id bigint NOT NULL AUTO_INCREMENT PRIMARY KEY,
 member_id bigint NOT NULL, activity_id bigint NOT NULL, request_id varchar(64) NOT NULL,
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_share_event(member_id,request_id), KEY ix_share_activity(activity_id,member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
