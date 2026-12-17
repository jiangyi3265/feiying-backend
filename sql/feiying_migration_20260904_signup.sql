-- 飞鹰越野报名幂等与唯一约束升级
-- 执行前请先备份 feiying 数据库。

alter table fy_signup
  add column request_id varchar(64) default null comment '客户端幂等请求ID' after signup_no,
  add unique key uk_signup_no (signup_no),
  add unique key uk_signup_request (request_id);
