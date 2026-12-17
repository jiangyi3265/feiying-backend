-- 飞鹰业务增量迁移：密码登录与手机号唯一约束
-- 仅用于已执行过 feiying_schema.sql 的数据库；全新数据库无需执行。
-- 执行前必须备份数据库。

alter table fy_member
  add column password_hash varchar(100) default null comment '密码哈希（禁止返回客户端）' after phone;

alter table fy_member drop index idx_member_phone;
alter table fy_member add unique key uk_member_phone (phone);
