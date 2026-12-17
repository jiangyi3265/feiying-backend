-- Incremental and repeatable. Apply before deploying the new backend; never reload ry_*.sql.
SET @fy_session_column = (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_user' AND column_name='auth_version');
SET @fy_session_sql = IF(@fy_session_column=0, 'ALTER TABLE sys_user ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0 COMMENT ''账号会话撤销版本''', 'SELECT 1');
PREPARE fy_session_stmt FROM @fy_session_sql;
EXECUTE fy_session_stmt;
DEALLOCATE PREPARE fy_session_stmt;
