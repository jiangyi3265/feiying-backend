-- Additive migration. Never reload the destructive demo initialization scripts.
SET NAMES utf8mb4;
CREATE TABLE IF NOT EXISTS fy_stock (
 product_id bigint PRIMARY KEY, on_hand int NOT NULL DEFAULT 0, reserved int NOT NULL DEFAULT 0,
 update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT ck_fy_stock CHECK(on_hand >= 0 AND reserved >= 0 AND reserved <= on_hand)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_stock_movement (
 movement_id bigint PRIMARY KEY AUTO_INCREMENT, event_key varchar(80) NOT NULL UNIQUE,
 product_id bigint NOT NULL, delta int NOT NULL, reason varchar(200) NOT NULL,
 operator_name varchar(64) NOT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_stock_product(product_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_shop_order (
 order_id bigint PRIMARY KEY AUTO_INCREMENT, order_no varchar(40) NOT NULL UNIQUE,
 member_id bigint NOT NULL, request_id varchar(64) NOT NULL, product_id bigint NOT NULL,
 product_title varchar(200) NOT NULL, product_image varchar(500), quantity int NOT NULL,
 unit_cents bigint NOT NULL, total_cents bigint NOT NULL, order_status varchar(20) NOT NULL DEFAULT 'UNPAID',
 recipient varchar(40) NOT NULL, phone varchar(20) NOT NULL, address varchar(300) NOT NULL,
 carrier varchar(80), tracking_no varchar(80), transaction_id varchar(80) UNIQUE,
 expire_time datetime NOT NULL, paid_time datetime, shipped_time datetime, completed_time datetime,
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE KEY uk_order_request(member_id,request_id), KEY idx_order_member(member_id,create_time),
 KEY idx_order_status(order_status,expire_time), KEY idx_order_product(product_id),
 CONSTRAINT ck_fy_order_money CHECK(quantity BETWEEN 1 AND 99 AND unit_cents > 0 AND total_cents=unit_cents*quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_shop_refund (
 refund_id bigint PRIMARY KEY AUTO_INCREMENT, refund_no varchar(40) NOT NULL UNIQUE,
 order_id bigint NOT NULL UNIQUE, member_id bigint NOT NULL, amount_cents bigint NOT NULL,
 reason varchar(200) NOT NULL, refund_status varchar(20) NOT NULL DEFAULT 'REQUESTED',
 provider_refund_id varchar(80) UNIQUE, audit_remark varchar(200),
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_refund_member(member_id), CONSTRAINT ck_refund_amount CHECK(amount_cents > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_commerce_event (
 event_id bigint PRIMARY KEY AUTO_INCREMENT, event_key varchar(100) NOT NULL UNIQUE,
 order_id bigint NOT NULL, event_type varchar(30) NOT NULL, amount_cents bigint NOT NULL DEFAULT 0,
 operator_name varchar(64) NOT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_event_order(order_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO sys_menu(menu_name,parent_id,order_num,path,component,menu_type,visible,status,perms,icon,create_by,create_time)
SELECT '商城订单',2000,11,'shopOrder','feiying/shopOrder/index','C','0','0','feiying:shopOrder:list','shopping','commerce-migration',now()
WHERE NOT EXISTS(SELECT 1 FROM sys_menu WHERE component='feiying/shopOrder/index');
INSERT INTO sys_menu(menu_name,parent_id,order_num,path,menu_type,visible,status,perms,create_by,create_time)
SELECT '订单处理',m.menu_id,1,'','F','0','0','feiying:shopOrder:edit','commerce-migration',now() FROM sys_menu m
WHERE m.component='feiying/shopOrder/index' AND NOT EXISTS(SELECT 1 FROM sys_menu WHERE perms='feiying:shopOrder:edit');
