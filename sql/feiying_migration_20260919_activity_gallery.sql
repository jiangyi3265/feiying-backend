-- Additive and repeatable. Existing cover/video values remain untouched.
SET @gallery_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'fy_activity' AND column_name = 'gallery_images');
SET @gallery_sql = IF(@gallery_exists = 0,
  'ALTER TABLE fy_activity ADD COLUMN gallery_images TEXT NULL COMMENT ''详情补充图片JSON，主封面为第一张'' AFTER image',
  'SELECT 1');
PREPARE gallery_statement FROM @gallery_sql;
EXECUTE gallery_statement;
DEALLOCATE PREPARE gallery_statement;
