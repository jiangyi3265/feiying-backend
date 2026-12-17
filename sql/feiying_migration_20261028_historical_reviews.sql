-- Historical testimonials are separate from booking reviews and all reputation counters.
CREATE TABLE IF NOT EXISTS fy_historical_review (
  id BIGINT NOT NULL AUTO_INCREMENT,
  import_key VARCHAR(64) NOT NULL,
  activity_id BIGINT NOT NULL,
  display_name VARCHAR(40) NOT NULL,
  source_name VARCHAR(100) NOT NULL,
  travel_date DATE NOT NULL,
  content VARCHAR(2000) NOT NULL,
  authorization_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
  authorized_on DATE NOT NULL,
  authorization_note VARCHAR(1000) NOT NULL,
  visible BOOLEAN NOT NULL DEFAULT FALSE,
  revision INT NOT NULL DEFAULT 1,
  created_by VARCHAR(64) NOT NULL,
  updated_by VARCHAR(64) NOT NULL,
  create_time DATETIME NOT NULL,
  update_time DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_historical_review_import (import_key),
  KEY idx_historical_review_activity (activity_id, visible, travel_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='已获展示授权的历史客户评价，不参与平台评分';
