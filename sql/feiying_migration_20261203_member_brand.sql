UPDATE fy_member
SET nick_name = '环球会员'
WHERE create_by = 'wechat'
  AND BINARY nick_name IN ('飞鹰会员', '寰球会员');
