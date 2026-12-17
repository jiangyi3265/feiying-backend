-- Repeatable additive migration. Does not associate articles with existing activities.
SET @article_exists = (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'fy_activity' AND column_name = 'official_article_url');
SET @article_sql = IF(@article_exists = 0,
  'ALTER TABLE fy_activity ADD COLUMN official_article_url VARCHAR(2048) NULL DEFAULT NULL COMMENT ''公众号文章链接'' AFTER intro',
  'SELECT 1');
PREPARE article_statement FROM @article_sql;
EXECUTE article_statement;
DEALLOCATE PREPARE article_statement;
