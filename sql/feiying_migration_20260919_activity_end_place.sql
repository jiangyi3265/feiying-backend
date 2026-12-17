-- Add an independent arrival/end point. Preserve all existing location and gathering data.
SET @end_place_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='end_place');
SET @end_place_sql = IF(@end_place_exists=0,
  'ALTER TABLE fy_activity ADD COLUMN end_place VARCHAR(100) NULL DEFAULT NULL COMMENT ''结束地点'' AFTER gather_place',
  'SELECT 1');
PREPARE end_place_statement FROM @end_place_sql;
EXECUTE end_place_statement;
DEALLOCATE PREPARE end_place_statement;
