UPDATE fy_member
SET nick_name = '寰球会员'
WHERE create_by = 'wechat'
  AND BINARY nick_name IN ('环球会员', '飞鹰会员');
