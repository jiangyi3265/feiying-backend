-- 在长线自驾后增加短线自驾，可重复执行。
START TRANSACTION;
SET @short_drive_missing = NOT EXISTS (
    SELECT 1 FROM sys_dict_data
    WHERE dict_type = 'fy_activity_category' AND dict_value = '短线自驾'
);
UPDATE sys_dict_data SET dict_sort = dict_sort + 1
WHERE dict_type = 'fy_activity_category' AND dict_sort >= 5 AND @short_drive_missing;
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '短线自驾', '短线自驾', 'fy_activity_category', '', 'primary', 'N', '0', 'admin', NOW(), '1—3天的常规自驾路线'
WHERE @short_drive_missing;
COMMIT;

-- 执行后失效 Redis 的 sys_dict:fy_activity_category 缓存。
