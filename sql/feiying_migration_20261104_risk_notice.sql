-- 活动草稿允许完整风险提示正文，发布表不能再用 varchar(1000) 截断。
-- MEDIUMTEXT 可以容纳草稿接口允许的 2 MB 内容；保留全部已有文字。
-- 仅扩大列容量，不修改活动、团期、订单或草稿业务内容。
ALTER TABLE fy_activity
  MODIFY COLUMN risk_notice MEDIUMTEXT NULL COMMENT '风险提示正文，与草稿完整保存';
