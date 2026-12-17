-- ============================================================
-- 飞鹰越野 · 业务演示数据（与用户端页面一一对应）
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 feiying < sql/feiying_data.sql
-- ============================================================

SET NAMES utf8mb4;

delete from fy_favorite;
delete from fy_withdraw;
delete from fy_promotion_stat;
delete from fy_promotion_customer;
delete from fy_signup;
delete from fy_vehicle_recommend;
delete from fy_vehicle;
delete from fy_member;
delete from fy_product;
delete from fy_product_category;
delete from fy_story;
delete from fy_activity_guarantee;
delete from fy_activity_itinerary;
delete from fy_activity;

-- ----------------------------
-- 活动
-- ----------------------------
insert into fy_activity values(1, '川西雪山秘境', '/static/images/mountain-car.jpg', '重越野', '9月12日-16日', '5天4夜', '甘孜州', '成都', '成都 → 康定 → 子梅垭口 → 甘孜',
  3680.00, 4.9, 96, '招募中', 3, 24, 'N',
  '沿川西经典高原线路推进，穿越垭口与雪山牧场，夜宿高山营地，适合有一定高原驾驶经验的车队成员。',
  '本活动海拔落差大，存在高原反应、道路结冰与落石风险，报名即视为已知晓并接受风险。',
  1, '0', '0', 'admin', sysdate(), '', null, null);

insert into fy_activity values(2, '腾格里沙漠穿越', '/static/images/desert-convoy.jpg', '重越野', '9月18日-21日', '4天3夜', '阿拉善', '银川', '银川 → 阿拉善左旗 → 腾格里腹地',
  2980.00, 4.9, 128, '招募中', 2, 24, 'Y',
  '穿越腾格里沙漠腹地，感受沙海孤烟、星空营地与越野挑战，体验无人区的壮阔与安静。',
  '本活动为沙漠穿越路线，存在沙陷、滑坡、极端天气等风险，报名即视为已知晓并接受风险。',
  2, '0', '0', 'admin', sysdate(), '', null, null);

insert into fy_activity values(3, '贡嘎环线秘境穿越', '/static/images/snow-trail.jpg', '长线自驾', '10月2日-6日', '5天4夜', '康定', '成都', '成都 → 泸定 → 贡嘎环线 → 石棉',
  4280.00, 4.8, 74, '招募中', 1, 20, 'N',
  '环贡嘎主峰行进，兼顾观景与轻度越野路段，行程节奏平缓，适合首次参加长线自驾的车主。',
  '部分路段为碎石与临崖便道，雨季易塌方，请按领队要求控制车距与车速。',
  3, '0', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 活动行程（活动2 腾格里沙漠穿越）
-- ----------------------------
insert into fy_activity_itinerary values(1, 2, 'D1', '银川集合', '车辆检查、装备确认、领队说明会与欢迎晚餐。', 1, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(2, 2, 'D2', '阿拉善左旗', '沙漠驾驶训练，熟悉编队、胎压和脱困操作。', 2, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(3, 2, 'D3', '腾格里腹地', '核心穿越、星空营地与现场影像记录。', 3, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(4, 2, 'D4', '安全返程', '营地收整、车辆复检，车队返回银川解散。', 4, 'admin', sysdate(), '', null);

insert into fy_activity_itinerary values(5, 1, 'D1', '成都集合', '车队会合、装备清点与高原驾驶注意事项说明。', 1, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(6, 1, 'D2', '康定过夜', '翻越折多山，适应海拔并检查车辆状态。', 2, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(7, 1, 'D3', '子梅垭口', '雪山观景与高原越野路段，夜宿高山营地。', 3, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(8, 1, 'D4', '甘孜草原', '草原穿越与牧场补给，收集沿途影像。', 4, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(9, 1, 'D5', '返程成都', '车辆复检、行程总结，车队返回成都解散。', 5, 'admin', sysdate(), '', null);

insert into fy_activity_itinerary values(10, 3, 'D1', '成都出发', '集合编队，沿雅康高速前往泸定。', 1, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(11, 3, 'D2', '贡嘎西坡', '环线推进，观景点停靠与摄影。', 2, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(12, 3, 'D3', '高山营地', '轻度越野路段与营地扎营体验。', 3, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(13, 3, 'D4', '环线东段', '穿越林区便道，途经观景垭口。', 4, 'admin', sysdate(), '', null);
insert into fy_activity_itinerary values(14, 3, 'D5', '石棉解散', '车辆复检后返回成都解散。', 5, 'admin', sysdate(), '', null);

-- ----------------------------
-- 活动保障
-- ----------------------------
insert into fy_activity_guarantee values(1, 2, '◎', '专业领队', '资深越野领队', '配备熟悉路线的专业领队与导航员，全程统一车队节奏。', 1, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(2, 2, '◇', '保险',     '高额户外险',   '包含活动期间的户外意外与紧急救援保险，报名后生效。',   2, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(3, 2, '▰', '保障车',   '全程跟队保障', '保障车携带常用救援工具、基础配件和公共通讯设备。',     3, 'admin', sysdate(), '', null);

insert into fy_activity_guarantee values(4, 1, '◎', '专业领队', '高原线路领队', '领队具备多年川西高原带队经验，负责编队与节奏控制。', 1, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(5, 1, '◇', '保险',     '高原意外险',   '含高原意外与紧急转运保障，报名后自动生效。',         2, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(6, 1, '▰', '保障车',   '全程跟队保障', '保障车随队提供氧气、常用药品与救援工具。',           3, 'admin', sysdate(), '', null);

insert into fy_activity_guarantee values(7, 3, '◎', '专业领队', '长线自驾领队', '领队负责路线规划、住宿协调与突发情况处理。',         1, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(8, 3, '◇', '保险',     '户外意外险',   '覆盖行程期间户外意外与道路救援。',                   2, 'admin', sysdate(), '', null);
insert into fy_activity_guarantee values(9, 3, '▰', '保障车',   '重点路段跟队', '在碎石与临崖路段安排保障车跟队。',                   3, 'admin', sysdate(), '', null);

-- ----------------------------
-- 发现页种草内容
-- ----------------------------
insert into fy_story values(1, '贡嘎环线秘境穿越', '7天6夜 · 进阶路线', '/static/images/snow-trail.jpg',  1, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_story values(2, '滇西北秘境轻越野', '5天4夜 · 轻越野',   '/static/images/forest-trail.jpg', 2, '0', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 商品分类
-- ----------------------------
insert into fy_product_category values(1, '救援装备', '⌁', 1, '0', 'admin', sysdate(), '', null);
insert into fy_product_category values(2, '露营',     '△', 2, '0', 'admin', sysdate(), '', null);
insert into fy_product_category values(3, '灯光',     '◫', 3, '0', 'admin', sysdate(), '', null);
insert into fy_product_category values(4, '轮胎',     '◉', 4, '0', 'admin', sysdate(), '', null);
insert into fy_product_category values(5, '改装服务', '⌕', 5, '0', 'admin', sysdate(), '', null);

-- ----------------------------
-- 商品
-- ----------------------------
insert into fy_product values(1, '越野动能拖车绳',   '/static/images/recovery-rope.jpg', '救援装备', '破断力 12 吨',        268.00, '热销', 1, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_product values(2, '高亮辅助射灯',     '/static/images/aux-lamp.jpg',      '灯光',     '7 寸 · 组合光型',      680.00, '新品', 2, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_product values(3, '车载数字充气泵',   '/static/images/inflator.jpg',      '救援装备', '无线保温 · 自动停充',  298.00, '',     3, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_product values(4, '户外保温箱 35L',   '/static/images/camp-box.jpg',      '露营',     '无级保温 · 耐用抗压',  298.00, '',     4, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_product values(5, '前杠拖车钩',       '/static/images/tow-hook.jpg',      '改装服务', '合金锻造 · 含安装',    480.00, '',     5, '0', '0', 'admin', sysdate(), '', null, null);
insert into fy_product values(6, '车载电台套装',     '/static/images/radio.jpg',         '改装服务', '车队通信 · 含天线',    1280.00, '',    6, '0', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 会员
-- ----------------------------
insert into fy_member(member_id, open_id, phone, password_hash, nick_name, avatar, level_name,
  earnings, withdrawable, share_count, visit_count, convert_count, status, del_flag,
  create_by, create_time, update_by, update_time, remark)
values(1, 'demo_openid_feiying', '13800000000', null, '寰球会员', '/static/images/member-avatar.jpg', '探路者 Lv.3',
  3680.00, 2420.00, 128, 486, 24, '0', '0', 'admin', sysdate(), '', null, '演示数据，不可用于免密登录');
insert into fy_member(member_id, open_id, phone, password_hash, nick_name, avatar, level_name,
  earnings, withdrawable, share_count, visit_count, convert_count, status, del_flag,
  create_by, create_time, update_by, update_time, remark)
values(2, '', '13900000001', null, '山野向北', '/static/images/white-vehicle.jpg', '探路者 Lv.1',
  0.00, 0.00, 12, 40, 2, '0', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 车辆档案
-- ----------------------------
insert into fy_vehicle values(1, 1, '寰球大白', '硬派越野SUV', '川A·F8888', '2019年06月', '绞盘,护板,辅助灯,升高,AT轮胎,救援绳',
  '/static/images/vehicle-profile.jpg', 86, 'Y', '0', 'admin', sysdate(), '', null, null);
insert into fy_vehicle values(2, 2, '山野小蓝', '城市SUV', '川B·A1234', '2021年03月', '升高,AT轮胎',
  '/static/images/white-vehicle.jpg', 52, 'Y', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 改装推荐
-- ----------------------------
insert into fy_vehicle_recommend values(1, '补充前杠拖车钩', '前杠拖车钩可在脱困时提供可靠连接点。',         '/static/images/tow-hook.jpg', '高优先级', 5, 1, '0', 'admin', sysdate(), '', null);
insert into fy_vehicle_recommend values(2, '升级车载电台',   '长途穿越建议配备车载电台，保障车队通信安全。', '/static/images/radio.jpg',    '中优先级', 6, 2, '0', 'admin', sysdate(), '', null);

-- ----------------------------
-- 活动报名
-- ----------------------------
insert into fy_signup values(1, 'FY20260901001', 2, '腾格里沙漠穿越', 1, 1, '寰球会员', '13800000000', 1, 2980.00, '待付款', '0', 'admin', sysdate(), '', null, null);
insert into fy_signup values(2, 'FY20260812002', 1, '川西雪山秘境',   1, 1, '寰球会员', '13800000000', 2, 7360.00, '进行中', '0', 'admin', sysdate(), '', null, null);
insert into fy_signup values(3, 'FY20260705003', 3, '贡嘎环线秘境穿越', 1, 1, '寰球会员', '13800000000', 1, 4280.00, '已完成', '0', 'admin', sysdate(), '', null, null);
insert into fy_signup values(4, 'FY20260618004', 1, '川西雪山秘境',   1, 1, '寰球会员', '13800000000', 1, 3680.00, '已完成', '0', 'admin', sysdate(), '', null, null);
insert into fy_signup values(5, 'FY20260902005', 2, '腾格里沙漠穿越', 2, 2, '山野向北', '13900000001', 1, 2980.00, '待付款', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 推广客户与佣金
-- ----------------------------
insert into fy_promotion_customer values(1, 1, '山野****', 1, '川西雪山秘境',   '/static/images/snow-trail.jpg', 180.00, '待结算', '0', 'admin', sysdate(), '', null, null);
insert into fy_promotion_customer values(2, 1, '越野****', 2, '腾格里沙漠穿越', '/static/images/desert-car.jpg', 320.00, '已结算', '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 推广近7日统计（与用户端趋势图对应）
-- ----------------------------
insert into fy_promotion_stat values(1, 1, date_sub(curdate(), interval 6 day), 28, 18, 2, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(2, 1, date_sub(curdate(), interval 5 day), 42, 30, 4, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(3, 1, date_sub(curdate(), interval 4 day), 65, 47, 7, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(4, 1, date_sub(curdate(), interval 3 day), 58, 39, 6, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(5, 1, date_sub(curdate(), interval 2 day), 72, 56, 9, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(6, 1, date_sub(curdate(), interval 1 day), 54, 42, 5, 'admin', sysdate(), '', null);
insert into fy_promotion_stat values(7, 1, curdate(),                           61, 49, 8, 'admin', sysdate(), '', null);

-- ----------------------------
-- 提现申请
-- ----------------------------
insert into fy_withdraw(withdraw_id, request_id, member_id, amount, withdraw_status, audit_remark,
  audit_time, del_flag, create_by, create_time, update_by, update_time, remark)
values(1, null, 1, 800.00, '已打款', '已通过对公转账打款', sysdate(), '0', 'admin', sysdate(), '', null, null);

-- ----------------------------
-- 收藏
-- ----------------------------
insert into fy_favorite values(1, 1, 'activity', 2, sysdate());
insert into fy_favorite values(2, 1, 'story', 2, sysdate());
