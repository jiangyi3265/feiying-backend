-- Incremental repair only; never reload the destructive initial schema.
-- Existing custom dictionary values are preserved. Safe to run repeatedly.
START TRANSACTION;
INSERT INTO sys_dict_type(dict_name,dict_type,status,create_by,create_time)
SELECT '通知类型','sys_notice_type','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type='sys_notice_type');
INSERT INTO sys_dict_type(dict_name,dict_type,status,create_by,create_time)
SELECT '通知状态','sys_notice_status','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type='sys_notice_status');
INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time)
SELECT 1,'通知','1','sys_notice_type','warning','Y','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='sys_notice_type' AND dict_value='1');
INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time)
SELECT 2,'公告','2','sys_notice_type','success','N','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='sys_notice_type' AND dict_value='2');
INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time)
SELECT 1,'正常','0','sys_notice_status','primary','Y','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='sys_notice_status' AND dict_value='0');
INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time)
SELECT 2,'关闭','1','sys_notice_status','danger','N','0','admin',NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='sys_notice_status' AND dict_value='1');
COMMIT;
