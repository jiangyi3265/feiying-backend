-- Platform-authored content is separate from customer reviews and all reputation counters.
CREATE TABLE IF NOT EXISTS fy_official_share (
  id BIGINT NOT NULL AUTO_INCREMENT,
  request_key VARCHAR(64) NOT NULL,
  activity_id BIGINT NOT NULL,
  heading VARCHAR(60) NOT NULL DEFAULT '',
  content VARCHAR(2000) NOT NULL,
  images TEXT NOT NULL,
  visible BOOLEAN NOT NULL DEFAULT FALSE,
  published_at DATETIME NULL,
  revision INT NOT NULL DEFAULT 1,
  created_by VARCHAR(64) NOT NULL,
  updated_by VARCHAR(64) NOT NULL,
  create_time DATETIME NOT NULL,
  update_time DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_official_share_request (request_key),
  KEY idx_official_share_activity (activity_id, visible, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='官方路线图文，不参与客户评分或出行统计';
