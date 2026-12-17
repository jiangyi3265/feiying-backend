-- 团期预告独立于正式报名团期；旧活动保持为空。可重复执行。
SET @schedule_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='schedule_text');
SET @schedule_sql = IF(@schedule_exists=0,
  'ALTER TABLE fy_activity ADD COLUMN schedule_text TEXT NULL COMMENT ''团期预告（每行一期计划）'' AFTER date_text',
  'SELECT 1');
PREPARE schedule_statement FROM @schedule_sql;
EXECUTE schedule_statement;
DEALLOCATE PREPARE schedule_statement;
