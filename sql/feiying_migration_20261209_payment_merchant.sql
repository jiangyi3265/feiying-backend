-- NULL identifies the original merchant on payments initiated before multi-merchant routing.
SET @fy_merchant_sql = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_business_payment' AND column_name='wechat_mchid'),
    'SELECT 1','ALTER TABLE fy_business_payment ADD COLUMN wechat_mchid VARCHAR(20) NULL');
PREPARE fy_merchant_stmt FROM @fy_merchant_sql;
EXECUTE fy_merchant_stmt;
DEALLOCATE PREPARE fy_merchant_stmt;

SET @fy_merchant_sql = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='fy_business_payout' AND column_name='wechat_mchid'),
    'SELECT 1','ALTER TABLE fy_business_payout ADD COLUMN wechat_mchid VARCHAR(20) NULL');
PREPARE fy_merchant_stmt FROM @fy_merchant_sql;
EXECUTE fy_merchant_stmt;
DEALLOCATE PREPARE fy_merchant_stmt;
