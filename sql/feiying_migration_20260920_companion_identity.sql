-- Encrypted companion identities use the existing companions JSON column.
-- Full identity access is separate from normal signup list/edit/export permissions.
INSERT INTO sys_menu (menu_name,parent_id,order_num,path,menu_type,visible,status,perms,create_by,create_time)
SELECT '同行人保险资料',menu_id,7,'','F','0','0','feiying:signup:identity','admin',NOW()
FROM (SELECT menu_id FROM sys_menu WHERE perms='feiying:signup:list' LIMIT 1) parent
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms='feiying:signup:identity');
