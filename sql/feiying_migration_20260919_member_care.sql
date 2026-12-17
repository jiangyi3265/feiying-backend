-- Additive, repeatable; no existing identities are fabricated or imported.
SET @care_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='real_name');
SET @care_sql=IF(@care_exists=0, 'ALTER TABLE fy_member ADD COLUMN real_name VARCHAR(50) NULL', 'SELECT 1');
PREPARE care_statement FROM @care_sql;
EXECUTE care_statement;
DEALLOCATE PREPARE care_statement;
SET @care_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='birthday');
SET @care_sql=IF(@care_exists=0, 'ALTER TABLE fy_member ADD COLUMN birthday DATE NULL', 'SELECT 1');
PREPARE care_statement FROM @care_sql;
EXECUTE care_statement;
DEALLOCATE PREPARE care_statement;
SET @care_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='id_card_cipher');
SET @care_sql=IF(@care_exists=0, 'ALTER TABLE fy_member ADD COLUMN id_card_cipher VARCHAR(256) NULL', 'SELECT 1');
PREPARE care_statement FROM @care_sql;
EXECUTE care_statement;
DEALLOCATE PREPARE care_statement;
SET @care_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='id_card_last4');
SET @care_sql=IF(@care_exists=0, 'ALTER TABLE fy_member ADD COLUMN id_card_last4 VARCHAR(4) NULL', 'SELECT 1');
PREPARE care_statement FROM @care_sql;
EXECUTE care_statement;
DEALLOCATE PREPARE care_statement;
SET @care_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_member' AND column_name='identity_consent_time');
SET @care_sql=IF(@care_exists=0, 'ALTER TABLE fy_member ADD COLUMN identity_consent_time DATETIME NULL', 'SELECT 1');
PREPARE care_statement FROM @care_sql;
EXECUTE care_statement;
DEALLOCATE PREPARE care_statement;
INSERT INTO sys_menu (menu_name,parent_id,order_num,path,menu_type,visible,status,perms,create_by,create_time)
SELECT '会员保险资料',menu_id,6,'','F','0','0','feiying:member:identity','admin',NOW() FROM (SELECT menu_id FROM sys_menu WHERE perms='feiying:member:list' LIMIT 1) parent
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms='feiying:member:identity');
