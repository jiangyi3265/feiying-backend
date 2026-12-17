-- Non-destructive optional migration. Apply before FEIYING_WECHAT_ENABLED=true.
-- Legacy fy_member.open_id is intentionally not imported: its origin and AppID are unverified.
-- Keep bindings for disabled/soft-deleted members; never transfer them implicitly.
CREATE TABLE IF NOT EXISTS fy_member_wechat (
  binding_id bigint(20) NOT NULL AUTO_INCREMENT,
  member_id bigint(20) NOT NULL,
  app_id varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  open_id varchar(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  union_id varchar(128) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  create_time datetime NOT NULL,
  PRIMARY KEY (binding_id),
  UNIQUE KEY uk_wechat_identity (app_id, open_id),
  UNIQUE KEY uk_wechat_member (app_id, member_id),
  CONSTRAINT fk_wechat_member FOREIGN KEY (member_id) REFERENCES fy_member (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='会员显式微信绑定';
