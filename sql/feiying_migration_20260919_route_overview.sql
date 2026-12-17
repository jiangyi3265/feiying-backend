-- Expand the existing field without rewriting any saved route text.
SET @route_overview_type = (SELECT data_type FROM information_schema.columns
  WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='route_text');
SET @route_overview_sql = IF(@route_overview_type='varchar',
  'ALTER TABLE fy_activity MODIFY COLUMN route_text TEXT NULL COMMENT ''行程速览（按天分行）''',
  'SELECT 1');
PREPARE route_overview_statement FROM @route_overview_sql;
EXECUTE route_overview_statement;
DEALLOCATE PREPARE route_overview_statement;
