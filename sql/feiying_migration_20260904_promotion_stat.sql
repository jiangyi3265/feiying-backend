-- 推广日统计幂等性约束：同一会员每天只能有一条统计。
-- 执行前应确认历史数据中没有 (member_id, stat_date) 重复。

alter table fy_promotion_stat
  add unique key uk_stat_member_date (member_id, stat_date);
