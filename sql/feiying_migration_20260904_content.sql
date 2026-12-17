-- Existing databases only. Fresh installations use feiying_schema.sql.
-- Check INFORMATION_SCHEMA.COLUMNS before applying; run once.
ALTER TABLE fy_story ADD COLUMN content MEDIUMTEXT COMMENT '种草正文（纯文本）' AFTER meta;
