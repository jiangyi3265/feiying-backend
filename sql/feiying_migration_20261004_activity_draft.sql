-- Additive migration: drafts never participate in public activity queries.
CREATE TABLE IF NOT EXISTS fy_activity_draft (
  draft_id varchar(36) NOT NULL,
  owner_id bigint NOT NULL,
  activity_id bigint DEFAULT NULL,
  title varchar(200) NOT NULL DEFAULT '',
  content_json longtext NOT NULL,
  base_revision varchar(64) NOT NULL DEFAULT '',
  version bigint NOT NULL DEFAULT 1,
  state varchar(16) NOT NULL DEFAULT 'DRAFT',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (draft_id),
  KEY idx_activity_draft_owner (owner_id, state, update_time),
  KEY idx_activity_draft_activity (activity_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='活动编辑草稿，与已发布内容分离';
