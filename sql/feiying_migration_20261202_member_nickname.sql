-- 微信建号曾使用“飞鹰会员”，之后使用“会员”。通用名称仅更新未经编辑的资料。
UPDATE fy_member
SET nick_name = '寰球会员'
WHERE create_by = 'wechat'
  AND (BINARY nick_name = '飞鹰会员'
       OR (BINARY nick_name = '会员' AND COALESCE(update_by, '') = '' AND update_time IS NULL));
