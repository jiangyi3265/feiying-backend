-- Existing open/formed v4 trips, including approved scope for paid referrals.
-- Preserve historical orders, customer contracts, completed trips and prior rewards.
START TRANSACTION;
CREATE TEMPORARY TABLE referral_targets (id BIGINT PRIMARY KEY);
INSERT INTO referral_targets(id)
SELECT id FROM fy_trip
WHERE status IN ('OPEN','FORMED')
  AND JSON_EXTRACT(rules_json,'$.version') = 4
  AND JSON_EXTRACT(rules_json,'$.referral_bps') = 0
  AND JSON_EXTRACT(rules_json,'$.referral_fixed_cents') = 0
ORDER BY id FOR UPDATE;
UPDATE fy_trip t JOIN referral_targets r ON r.id=t.id
SET t.rules_json=JSON_SET(t.rules_json,'$.referral_bps',100), t.version=t.version+1;
INSERT INTO fy_operations_audit(actor,action,business_id,detail)
SELECT 'admin:deployment','SET_REFERRAL_RATE',id,'邀请转化按报名实付金额的1%计佣，固定佣金为0，已结算记录不变'
FROM referral_targets;
COMMIT;
DROP TEMPORARY TABLE referral_targets;
