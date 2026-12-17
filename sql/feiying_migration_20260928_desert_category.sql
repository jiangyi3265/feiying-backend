-- 补充沙漠活动分类；可重复执行，不改动已有活动的分类和业务数据。
INSERT INTO sys_dict_data (dict_sort,dict_label,dict_value,dict_type,css_class,list_class,is_default,status,create_by,create_time,remark)
SELECT 9,'沙漠','沙漠','fy_activity_category','','warning','N','0','admin',NOW(),'补充沙漠活动分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='fy_activity_category' AND dict_value='沙漠');

UPDATE sys_dict_data SET dict_label='沙漠',status='0'
WHERE dict_type='fy_activity_category' AND dict_value='沙漠' AND (dict_label<>'沙漠' OR status<>'0');

-- 已启动服务执行后，失效 Redis 的 sys_dict:fy_activity_category 缓存。
