-- Optional route-book QR image, additive and safe to run again.
SET @guide_qr_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'fy_activity' AND column_name = 'guide_qr_image');
SET @guide_qr_sql = IF(@guide_qr_exists = 0,
  'ALTER TABLE fy_activity ADD COLUMN guide_qr_image VARCHAR(255) NULL DEFAULT NULL COMMENT ''获取路书二维码图片'' AFTER official_article_url',
  'SELECT 1');
PREPARE guide_qr_statement FROM @guide_qr_sql;
EXECUTE guide_qr_statement;
DEALLOCATE PREPARE guide_qr_statement;
