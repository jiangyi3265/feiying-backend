-- Additive UI commerce upgrade; existing records and prices are preserved.
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_product' AND column_name='gallery_images');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_product ADD COLUMN gallery_images TEXT NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_product' AND column_name='intro_blocks');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_product ADD COLUMN intro_blocks MEDIUMTEXT NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_product' AND column_name='parameters_text');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_product ADD COLUMN parameters_text TEXT NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_product' AND column_name='purchase_notice');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_product ADD COLUMN purchase_notice TEXT NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_partner_store' AND column_name='image');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_partner_store ADD COLUMN image varchar(500) NOT NULL DEFAULT ''''','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_partner_store' AND column_name='latitude');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_partner_store ADD COLUMN latitude decimal(10,7) NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_partner_store' AND column_name='longitude');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_partner_store ADD COLUMN longitude decimal(10,7) NULL','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_partner_store' AND column_name='opening_hours');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_partner_store ADD COLUMN opening_hours varchar(100) NOT NULL DEFAULT ''''','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_partner_store' AND column_name='service_product_ids');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_partner_store ADD COLUMN service_product_ids varchar(1000) NOT NULL DEFAULT ''''','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
CREATE TABLE IF NOT EXISTS fy_member_address (
 id bigint PRIMARY KEY AUTO_INCREMENT, member_id bigint NOT NULL, recipient varchar(40) NOT NULL,
 phone varchar(20) NOT NULL, address varchar(300) NOT NULL, is_default boolean NOT NULL DEFAULT false,
 create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 KEY idx_address_member(member_id,is_default)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS fy_shop_order_item (
 order_id bigint NOT NULL,product_id bigint NOT NULL,title varchar(200) NOT NULL,image varchar(500),
 quantity int NOT NULL,unit_cents bigint NOT NULL,total_cents bigint NOT NULL,
 PRIMARY KEY(order_id,product_id),
 CONSTRAINT ck_shop_item_money CHECK(quantity BETWEEN 1 AND 99 AND unit_cents>0 AND total_cents=unit_cents*quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- CREATE TABLE LIKE may rename a check constraint. Match the exact legacy
-- single-line invariant as well as its original name; keep unrelated checks.
SET @ui_drop=(SELECT GROUP_CONCAT(CONCAT('DROP CHECK `',REPLACE(c.constraint_name,'`','``'),'`') SEPARATOR ', ')
 FROM information_schema.check_constraints c JOIN information_schema.table_constraints t
 ON t.constraint_schema=c.constraint_schema AND t.constraint_name=c.constraint_name
 WHERE t.constraint_schema=DATABASE() AND t.table_name='fy_shop_order'
 AND REPLACE(REPLACE(REPLACE(REPLACE(c.check_clause,'`',''),' ',''),'(',''),')','')='quantitybetween1and99andunit_cents>0andtotal_cents=unit_cents*quantity');
SET @ui_sql=IF(@ui_drop IS NULL,'SELECT 1',CONCAT('ALTER TABLE fy_shop_order ',@ui_drop));
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE() AND table_name='fy_shop_order' AND constraint_name='ck_fy_order_money');
SET @ui_sql=IF(@ui_exists>0,'ALTER TABLE fy_shop_order DROP CHECK ck_fy_order_money','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
SET @ui_exists=(SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema=DATABASE() AND table_name='fy_shop_order' AND constraint_name='ck_fy_order_totals');
SET @ui_sql=IF(@ui_exists=0,'ALTER TABLE fy_shop_order ADD CONSTRAINT ck_fy_order_totals CHECK(quantity BETWEEN 1 AND 1980 AND unit_cents>0 AND total_cents>0)','SELECT 1');
PREPARE ui_stmt FROM @ui_sql; EXECUTE ui_stmt; DEALLOCATE PREPARE ui_stmt;
