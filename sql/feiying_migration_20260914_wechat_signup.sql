-- 微信一键登录：允许会员没有手机号
--
-- 背景：fy_member.phone 原本是 `varchar(20) default ''` 且带唯一键 uk_member_phone。
-- 一键登录自动建号时没有手机号，插入会落到默认值 ''，第二个微信会员就会撞唯一键。
-- MySQL 的唯一索引允许多个 NULL，所以把默认值改成 NULL，并把已有的空串改成 NULL。
--
-- 非破坏性：只改列默认值并把空串规整为 NULL，不动任何业务数据。
-- 可重复执行。执行前请先备份 fy_member。

ALTER TABLE fy_member
  MODIFY COLUMN phone varchar(20) DEFAULT NULL COMMENT '手机号（微信一键登录的会员可为空）';

-- 唯一键保证最多只会有一行空串，这里把它规整成 NULL
UPDATE fy_member SET phone = NULL WHERE phone = '';
