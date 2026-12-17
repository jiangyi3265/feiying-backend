-- 飞鹰越野提现幂等升级
-- 执行前请先备份 feiying 数据库。

alter table fy_withdraw
  add column request_id varchar(64) default null comment '客户端幂等请求ID' after withdraw_id,
  add unique key uk_withdraw_request (request_id);
