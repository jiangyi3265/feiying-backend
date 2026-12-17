-- Incremental, no destructive initialization. Apply before starting this backend.
CREATE TABLE IF NOT EXISTS fy_activity_footprint (
 footprint_id BIGINT NOT NULL AUTO_INCREMENT,
 activity_id BIGINT NOT NULL,
 request_id VARCHAR(64) NOT NULL,
 title VARCHAR(80) NOT NULL,
 content VARCHAR(2000) NOT NULL,
 image VARCHAR(255) NOT NULL DEFAULT '',
 status CHAR(1) NOT NULL DEFAULT '1' COMMENT '0 published, 1 draft',
 version INT NOT NULL DEFAULT 0,
 del_flag CHAR(1) NOT NULL DEFAULT '0',
 create_by VARCHAR(64) NOT NULL,
 create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 update_by VARCHAR(64) NOT NULL,
 update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 PRIMARY KEY (footprint_id),
 UNIQUE KEY uk_footprint_request(activity_id,request_id),
 KEY idx_footprint_activity(activity_id,del_flag,status,footprint_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Activity field records, managed by activity editors';
