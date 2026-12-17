-- 非破坏性增量：活动/种草视频，房车露营与赛事分类。发布新后端前执行。
-- 车辆装备沿用 configs 字段，不清空或推断旧档案中未填写的答案。
SET @fy_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_activity' AND column_name='video')=0,
  'ALTER TABLE fy_activity ADD COLUMN video varchar(255) DEFAULT '''' COMMENT ''活动视频上传路径''', 'SELECT 1');
PREPARE fy_stmt FROM @fy_sql; EXECUTE fy_stmt; DEALLOCATE PREPARE fy_stmt;
SET @fy_sql = IF((SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_story' AND column_name='video')=0,
  'ALTER TABLE fy_story ADD COLUMN video varchar(255) DEFAULT '''' COMMENT ''内容视频上传路径''', 'SELECT 1');
PREPARE fy_stmt FROM @fy_sql; EXECUTE fy_stmt; DEALLOCATE PREPARE fy_stmt;

INSERT INTO sys_dict_data (dict_sort,dict_label,dict_value,dict_type,css_class,list_class,is_default,status,create_by,create_time,remark)
SELECT 6,'房车露营','房车露营','fy_activity_category','','primary','N','0','admin',NOW(),'户外生态新增分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='fy_activity_category' AND dict_value='房车露营');
INSERT INTO sys_dict_data (dict_sort,dict_label,dict_value,dict_type,css_class,list_class,is_default,status,create_by,create_time,remark)
SELECT 7,'赛事（场地赛）','赛事（场地赛）','fy_activity_category','','warning','N','0','admin',NOW(),'户外生态新增分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='fy_activity_category' AND dict_value='赛事（场地赛）');
INSERT INTO sys_dict_data (dict_sort,dict_label,dict_value,dict_type,css_class,list_class,is_default,status,create_by,create_time,remark)
SELECT 8,'赛事（拉力赛）','赛事（拉力赛）','fy_activity_category','','warning','N','0','admin',NOW(),'户外生态新增分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='fy_activity_category' AND dict_value='赛事（拉力赛）');
