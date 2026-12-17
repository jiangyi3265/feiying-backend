-- Existing paid signup amounts are immutable. Requests require manual approval.
CREATE TABLE IF NOT EXISTS fy_signup_refund_request (
 id bigint PRIMARY KEY AUTO_INCREMENT,
 signup_id bigint NOT NULL,
 member_id bigint NOT NULL,
 payment_id bigint NOT NULL,
 amount_cents bigint NOT NULL,
 reason varchar(500) NOT NULL,
 status varchar(24) NOT NULL DEFAULT 'PENDING',
 review_reason varchar(500) DEFAULT NULL,
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 reviewed_at datetime DEFAULT NULL,
 UNIQUE KEY uk_signup_refund_signup(signup_id),
 UNIQUE KEY uk_signup_refund_payment(payment_id),
 KEY idx_signup_refund_member(member_id),
 CONSTRAINT ck_signup_refund_amount CHECK(amount_cents>=0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time,remark)
SELECT 5,'退款中','退款中','fy_signup_status','warning','N','0','migration',now(),'由退款流程维护'
WHERE NOT EXISTS(SELECT 1 FROM sys_dict_data WHERE dict_type='fy_signup_status' AND dict_value='退款中');
INSERT INTO sys_dict_data(dict_sort,dict_label,dict_value,dict_type,list_class,is_default,status,create_by,create_time,remark)
SELECT 6,'已退款','已退款','fy_signup_status','info','N','0','migration',now(),'由退款渠道结果维护'
WHERE NOT EXISTS(SELECT 1 FROM sys_dict_data WHERE dict_type='fy_signup_status' AND dict_value='已退款');
