-- Additive and repeatable. NULL preserves legacy bookings whose names were not collected.
SET @companions_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'fy_signup' AND column_name = 'companions');
SET @companions_sql = IF(@companions_exists = 0,
  'ALTER TABLE fy_signup ADD COLUMN companions TEXT NULL COMMENT ''同行人名单JSON，不含联系人'' AFTER people_num', 'SELECT 1');
PREPARE companions_statement FROM @companions_sql;
EXECUTE companions_statement;
DEALLOCATE PREPARE companions_statement;

SET @version_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'fy_signup' AND column_name = 'companions_version');
SET @version_sql = IF(@version_exists = 0,
  'ALTER TABLE fy_signup ADD COLUMN companions_version INT NOT NULL DEFAULT 0 COMMENT ''名单修改版本'' AFTER companions', 'SELECT 1');
PREPARE version_statement FROM @version_sql;
EXECUTE version_statement;
DEALLOCATE PREPARE version_statement;
