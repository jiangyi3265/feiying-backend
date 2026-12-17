-- 核心数值业务约束。执行前须先备份，并确认历史数据没有负数或超范围值。

alter table fy_activity
  add constraint ck_activity_numeric check (price >= 0 and rating >= 0 and rating <= 5 and joined >= 0 and capacity >= 0 and joined <= capacity);

alter table fy_product
  add constraint ck_product_price check (price >= 0);

alter table fy_member
  add constraint ck_member_numeric check (earnings >= 0 and withdrawable >= 0 and share_count >= 0 and visit_count >= 0 and convert_count >= 0);

alter table fy_vehicle
  add constraint ck_vehicle_completion check (completion >= 0 and completion <= 100);

alter table fy_signup
  add constraint ck_signup_numeric check (people_num >= 1 and people_num <= 8 and amount >= 0);

alter table fy_promotion_customer
  add constraint ck_promotion_commission check (commission >= 0);

alter table fy_promotion_stat
  add constraint ck_promotion_stat_counts check (share_count >= 0 and click_count >= 0 and signup_count >= 0);

alter table fy_withdraw
  add constraint ck_withdraw_amount check (amount > 0);
