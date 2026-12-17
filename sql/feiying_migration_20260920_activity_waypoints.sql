-- 活动途经点：集合地点与结束地点之间经过的地方，按顺序用逗号分隔。
-- 只新增一列，可重复执行；不改动任何既有地点数据。
SET @waypoints_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='waypoints');
SET @waypoints_sql = IF(@waypoints_exists=0,
  'ALTER TABLE fy_activity ADD COLUMN waypoints VARCHAR(500) NULL DEFAULT NULL COMMENT ''途经点，按顺序逗号分隔'' AFTER gather_place',
  'SELECT 1');
PREPARE waypoints_statement FROM @waypoints_sql;
EXECUTE waypoints_statement;
DEALLOCATE PREPARE waypoints_statement;
