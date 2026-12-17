-- Additive, repeatable rich content storage. Legacy text remains untouched.
SET @rich_exists = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='intro_blocks');
SET @rich_sql = IF(@rich_exists=0, 'ALTER TABLE fy_activity ADD COLUMN intro_blocks MEDIUMTEXT NULL COMMENT ''有序图文内容''', 'SELECT 1');
PREPARE rich_statement FROM @rich_sql;
EXECUTE rich_statement;
DEALLOCATE PREPARE rich_statement;
SET @rich_exists = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_activity_itinerary' AND column_name='description_blocks');
SET @rich_sql = IF(@rich_exists=0, 'ALTER TABLE fy_activity_itinerary ADD COLUMN description_blocks MEDIUMTEXT NULL COMMENT ''有序图文内容''', 'SELECT 1');
PREPARE rich_statement FROM @rich_sql;
EXECUTE rich_statement;
DEALLOCATE PREPARE rich_statement;
