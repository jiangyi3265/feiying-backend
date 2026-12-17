-- Additive and repeatable. Existing sessions continue until the member's first reset.
SET @password_version_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='credential_version');
SET @password_version_sql=IF(@password_version_exists=0, 'ALTER TABLE fy_member ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE password_version_statement FROM @password_version_sql;
EXECUTE password_version_statement;
DEALLOCATE PREPARE password_version_statement;

INSERT INTO sys_menu (menu_name,parent_id,order_num,path,menu_type,visible,status,perms,create_by,create_time)
SELECT '重置会员密码',menu_id,7,'','F','0','0','feiying:member:resetPwd','admin',NOW()
FROM (SELECT menu_id FROM sys_menu WHERE perms='feiying:member:list' LIMIT 1) parent
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms='feiying:member:resetPwd');
-- Super administrators already have all permissions. Other roles must be granted this explicitly.
