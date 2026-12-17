-- ============================================================
-- 飞鹰越野 · 管理后台菜单与字典
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 feiying < sql/feiying_menu.sql
-- ============================================================

SET NAMES utf8mb4;

delete from sys_role_menu where menu_id >= 1;
delete from sys_menu where menu_id >= 1;

-- ----------------------------
-- 一级目录
-- ----------------------------
insert into sys_menu values('2000', '飞鹰越野', '0', '1', 'feiying', null, '', '', 1, 0, 'M', '0', '0', '', 'guide',       'admin', sysdate(), '', null, '飞鹰越野业务目录');
insert into sys_menu values('1',    '系统管理', '0', '9', 'system',  null, '', '', 1, 0, 'M', '0', '0', '', 'system',      'admin', sysdate(), '', null, '系统管理目录');

-- ----------------------------
-- 飞鹰业务菜单
-- ----------------------------
insert into sys_menu values('2010', '活动管理', '2000', '1',  'activity',        'feiying/activity/index',        '', '', 1, 0, 'C', '0', '0', 'feiying:activity:list',        'date-range',  'admin', sysdate(), '', null, '越野活动菜单');
insert into sys_menu values('2030', '种草内容', '2000', '2',  'story',           'feiying/story/index',           '', '', 1, 0, 'C', '0', '0', 'feiying:story:list',           'documentation','admin', sysdate(), '', null, '发现页内容菜单');
insert into sys_menu values('2050', '商品分类', '2000', '3',  'productCategory', 'feiying/productCategory/index', '', '', 1, 0, 'C', '0', '0', 'feiying:productCategory:list', 'tree-table',  'admin', sysdate(), '', null, '商品分类菜单');
insert into sys_menu values('2070', '商品管理', '2000', '4',  'product',         'feiying/product/index',         '', '', 1, 0, 'C', '0', '0', 'feiying:product:list',         'shopping',    'admin', sysdate(), '', null, '越野装备菜单');
insert into sys_menu values('2090', '会员管理', '2000', '5',  'member',          'feiying/member/index',          '', '', 1, 0, 'C', '0', '0', 'feiying:member:list',          'peoples',     'admin', sysdate(), '', null, '会员菜单');
insert into sys_menu values('2110', '车辆档案', '2000', '6',  'vehicle',         'feiying/vehicle/index',         '', '', 1, 0, 'C', '0', '0', 'feiying:vehicle:list',         'component',   'admin', sysdate(), '', null, '车辆档案菜单');
insert into sys_menu values('2130', '改装推荐', '2000', '7',  'recommend',       'feiying/recommend/index',       '', '', 1, 0, 'C', '0', '0', 'feiying:recommend:list',       'star',        'admin', sysdate(), '', null, '改装推荐菜单');
insert into sys_menu values('2150', '活动报名', '2000', '8',  'signup',          'feiying/signup/index',          '', '', 1, 0, 'C', '0', '0', 'feiying:signup:list',          'form',        'admin', sysdate(), '', null, '活动报名菜单');
insert into sys_menu values('2170', '推广客户', '2000', '9',  'promotion',       'feiying/promotion/index',       '', '', 1, 0, 'C', '0', '0', 'feiying:promotion:list',       'chart',       'admin', sysdate(), '', null, '推广佣金菜单');
insert into sys_menu values('2190', '提现申请', '2000', '10', 'withdraw',        'feiying/withdraw/index',        '', '', 1, 0, 'C', '0', '0', 'feiying:withdraw:list',        'money',       'admin', sysdate(), '', null, '提现申请菜单');

-- 活动管理按钮
insert into sys_menu values('2011', '活动查询', '2010', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:activity:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2012', '活动新增', '2010', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:activity:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2013', '活动修改', '2010', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:activity:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2014', '活动删除', '2010', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:activity:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2015', '活动导出', '2010', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:activity:export', '#', 'admin', sysdate(), '', null, '');

-- 种草内容按钮
insert into sys_menu values('2031', '内容查询', '2030', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:story:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2032', '内容新增', '2030', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:story:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2033', '内容修改', '2030', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:story:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2034', '内容删除', '2030', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:story:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2035', '内容导出', '2030', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:story:export', '#', 'admin', sysdate(), '', null, '');

-- 商品分类按钮
insert into sys_menu values('2051', '分类查询', '2050', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:productCategory:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2052', '分类新增', '2050', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:productCategory:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2053', '分类修改', '2050', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:productCategory:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2054', '分类删除', '2050', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:productCategory:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2055', '分类导出', '2050', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:productCategory:export', '#', 'admin', sysdate(), '', null, '');

-- 商品管理按钮
insert into sys_menu values('2071', '商品查询', '2070', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:product:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2072', '商品新增', '2070', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:product:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2073', '商品修改', '2070', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:product:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2074', '商品删除', '2070', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:product:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2075', '商品导出', '2070', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:product:export', '#', 'admin', sysdate(), '', null, '');

-- 会员管理按钮
insert into sys_menu values('2091', '会员查询', '2090', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:member:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2092', '会员新增', '2090', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:member:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2093', '会员修改', '2090', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:member:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2094', '会员删除', '2090', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:member:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2095', '会员导出', '2090', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:member:export', '#', 'admin', sysdate(), '', null, '');

-- 车辆档案按钮
insert into sys_menu values('2111', '车辆查询', '2110', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:vehicle:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2112', '车辆新增', '2110', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:vehicle:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2113', '车辆修改', '2110', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:vehicle:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2114', '车辆删除', '2110', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:vehicle:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2115', '车辆导出', '2110', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:vehicle:export', '#', 'admin', sysdate(), '', null, '');

-- 改装推荐按钮
insert into sys_menu values('2131', '推荐查询', '2130', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:recommend:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2132', '推荐新增', '2130', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:recommend:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2133', '推荐修改', '2130', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:recommend:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2134', '推荐删除', '2130', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:recommend:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2135', '推荐导出', '2130', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:recommend:export', '#', 'admin', sysdate(), '', null, '');

-- 活动报名按钮
insert into sys_menu values('2151', '报名查询', '2150', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:signup:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2152', '报名新增', '2150', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:signup:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2153', '报名修改', '2150', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:signup:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2154', '报名删除', '2150', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:signup:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2155', '报名导出', '2150', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:signup:export', '#', 'admin', sysdate(), '', null, '');

-- 推广客户按钮
insert into sys_menu values('2171', '推广查询', '2170', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:promotion:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2172', '推广新增', '2170', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:promotion:add',    '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2173', '推广修改', '2170', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:promotion:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2174', '推广删除', '2170', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:promotion:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2175', '推广导出', '2170', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:promotion:export', '#', 'admin', sysdate(), '', null, '');

-- 提现申请按钮
insert into sys_menu values('2191', '提现查询', '2190', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:withdraw:query',  '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2192', '提现审核', '2190', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:withdraw:edit',   '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2193', '提现删除', '2190', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:withdraw:remove', '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('2194', '提现导出', '2190', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'feiying:withdraw:export', '#', 'admin', sysdate(), '', null, '');

-- ----------------------------
-- 系统管理菜单（框架自带能力，便于维护字典与账号）
-- ----------------------------
insert into sys_menu values('100', '用户管理', '1', '1', 'user',   'system/user/index',   '', '', 1, 0, 'C', '0', '0', 'system:user:list',   'user',       'admin', sysdate(), '', null, '用户管理菜单');
insert into sys_menu values('101', '角色管理', '1', '2', 'role',   'system/role/index',   '', '', 1, 0, 'C', '0', '0', 'system:role:list',   'peoples',    'admin', sysdate(), '', null, '角色管理菜单');
insert into sys_menu values('102', '菜单管理', '1', '3', 'menu',   'system/menu/index',   '', '', 1, 0, 'C', '0', '0', 'system:menu:list',   'tree-table', 'admin', sysdate(), '', null, '菜单管理菜单');
insert into sys_menu values('103', '部门管理', '1', '4', 'dept',   'system/dept/index',   '', '', 1, 0, 'C', '0', '0', 'system:dept:list',   'tree',       'admin', sysdate(), '', null, '部门管理菜单');
insert into sys_menu values('104', '岗位管理', '1', '5', 'post',   'system/post/index',   '', '', 1, 0, 'C', '0', '0', 'system:post:list',   'post',       'admin', sysdate(), '', null, '岗位管理菜单');
insert into sys_menu values('105', '字典管理', '1', '6', 'dict',   'system/dict/index',   '', '', 1, 0, 'C', '0', '0', 'system:dict:list',   'dict',       'admin', sysdate(), '', null, '字典管理菜单');
insert into sys_menu values('106', '参数设置', '1', '7', 'config', 'system/config/index', '', '', 1, 0, 'C', '0', '0', 'system:config:list', 'edit',       'admin', sysdate(), '', null, '参数设置菜单');
insert into sys_menu values('107', '通知公告', '1', '8', 'notice', 'system/notice/index', '', '', 1, 0, 'C', '0', '0', 'system:notice:list', 'message',    'admin', sysdate(), '', null, '通知公告菜单');

insert into sys_menu values('1001', '用户查询', '100', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:query',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1002', '用户新增', '100', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:add',            '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1003', '用户修改', '100', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:edit',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1004', '用户删除', '100', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:remove',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1005', '用户导出', '100', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:export',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1006', '用户导入', '100', '6', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:import',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1007', '重置密码', '100', '7', '', '', '', '', 1, 0, 'F', '0', '0', 'system:user:resetPwd',       '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1008', '角色查询', '101', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:query',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1009', '角色新增', '101', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:add',            '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1010', '角色修改', '101', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:edit',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1011', '角色删除', '101', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:remove',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1012', '角色导出', '101', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'system:role:export',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1013', '菜单查询', '102', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:query',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1014', '菜单新增', '102', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:add',            '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1015', '菜单修改', '102', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:edit',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1016', '菜单删除', '102', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'system:menu:remove',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1017', '部门查询', '103', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:query',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1018', '部门新增', '103', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:add',            '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1019', '部门修改', '103', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:edit',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1020', '部门删除', '103', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'system:dept:remove',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1021', '岗位查询', '104', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:query',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1022', '岗位新增', '104', '2', '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:add',            '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1023', '岗位修改', '104', '3', '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:edit',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1024', '岗位删除', '104', '4', '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:remove',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1025', '岗位导出', '104', '5', '', '', '', '', 1, 0, 'F', '0', '0', 'system:post:export',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1026', '字典查询', '105', '1', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:query',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1027', '字典新增', '105', '2', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:add',           '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1028', '字典修改', '105', '3', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:edit',          '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1029', '字典删除', '105', '4', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:remove',        '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1030', '字典导出', '105', '5', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:dict:export',        '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1031', '参数查询', '106', '1', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:config:query',       '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1032', '参数新增', '106', '2', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:config:add',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1033', '参数修改', '106', '3', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:config:edit',        '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1034', '参数删除', '106', '4', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:config:remove',      '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1035', '参数导出', '106', '5', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:config:export',      '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1036', '公告查询', '107', '1', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:query',       '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1037', '公告新增', '107', '2', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:add',         '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1038', '公告修改', '107', '3', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:edit',        '#', 'admin', sysdate(), '', null, '');
insert into sys_menu values('1039', '公告删除', '107', '4', '#', '', '', '', 1, 0, 'F', '0', '0', 'system:notice:remove',      '#', 'admin', sysdate(), '', null, '');

-- ----------------------------
-- 业务字典
-- ----------------------------
delete from sys_dict_data where dict_type like 'fy_%';
delete from sys_dict_type where dict_type like 'fy_%';

insert into sys_dict_type values(100, '活动分类',   'fy_activity_category', '0', 'admin', sysdate(), '', null, '活动分类列表');
insert into sys_dict_type values(101, '招募状态',   'fy_recruit_status',    '0', 'admin', sysdate(), '', null, '活动招募状态');
insert into sys_dict_type values(102, '报名状态',   'fy_signup_status',     '0', 'admin', sysdate(), '', null, '活动报名状态');
insert into sys_dict_type values(103, '结算状态',   'fy_settle_status',     '0', 'admin', sysdate(), '', null, '佣金结算状态');
insert into sys_dict_type values(104, '提现状态',   'fy_withdraw_status',   '0', 'admin', sysdate(), '', null, '提现审核状态');
insert into sys_dict_type values(105, '上架状态',   'fy_shelf_status',      '0', 'admin', sysdate(), '', null, '内容上下架状态');
insert into sys_dict_type values(106, '推荐优先级', 'fy_priority',          '0', 'admin', sysdate(), '', null, '改装推荐优先级');
insert into sys_dict_type values(107, '是否标记',   'fy_yes_no',            '0', 'admin', sysdate(), '', null, '是否标记');

insert into sys_dict_data values(100, 1, '轻露营',   '轻露营',   'fy_activity_category', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(101, 2, '轻越野',   '轻越野',   'fy_activity_category', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(102, 3, '重越野',   '重越野',   'fy_activity_category', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(103, 4, '长线自驾', '长线自驾', 'fy_activity_category', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(104, 5, '无人区',   '无人区',   'fy_activity_category', '', 'danger',  'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(110, 1, '招募中',   '招募中',   'fy_recruit_status', '', 'success', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(111, 2, '即将满员', '即将满员', 'fy_recruit_status', '', 'warning', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(112, 3, '已结束',   '已结束',   'fy_recruit_status', '', 'info',    'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(120, 1, '待付款', '待付款', 'fy_signup_status', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(121, 2, '进行中', '进行中', 'fy_signup_status', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(122, 3, '已完成', '已完成', 'fy_signup_status', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(123, 4, '已取消', '已取消', 'fy_signup_status', '', 'info',    'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(130, 1, '待结算', '待结算', 'fy_settle_status', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(131, 2, '已结算', '已结算', 'fy_settle_status', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(140, 1, '待审核', '待审核', 'fy_withdraw_status', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(141, 2, '已打款', '已打款', 'fy_withdraw_status', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(142, 3, '已驳回', '已驳回', 'fy_withdraw_status', '', 'danger',  'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(150, 1, '上架', '0', 'fy_shelf_status', '', 'success', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(151, 2, '下架', '1', 'fy_shelf_status', '', 'danger',  'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(160, 1, '高优先级', '高优先级', 'fy_priority', '', 'danger',  'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(161, 2, '中优先级', '中优先级', 'fy_priority', '', 'warning', 'Y', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(162, 3, '低优先级', '低优先级', 'fy_priority', '', 'info',    'N', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_data values(170, 1, '是', 'Y', 'fy_yes_no', '', 'success', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(171, 2, '否', 'N', 'fy_yes_no', '', 'info',    'Y', '0', 'admin', sysdate(), '', null, '');

insert into sys_dict_type values(108, '车辆改装配置', 'fy_vehicle_config', '0', 'admin', sysdate(), '', null, '车辆档案可选改装配置');

insert into sys_dict_data values(180, 1, '绞盘',    '绞盘',    'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(181, 2, '护板',    '护板',    'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(182, 3, '辅助灯',  '辅助灯',  'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(183, 4, '升高',    '升高',    'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(184, 5, 'AT轮胎',  'AT轮胎',  'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');
insert into sys_dict_data values(185, 6, '救援绳',  '救援绳',  'fy_vehicle_config', '', 'primary', 'N', '0', 'admin', sysdate(), '', null, '');

-- 沙漠活动分类（与增量迁移保持一致）
-- 补充沙漠活动分类；可重复执行，不改动已有活动的分类和业务数据。
INSERT INTO sys_dict_data (dict_sort,dict_label,dict_value,dict_type,css_class,list_class,is_default,status,create_by,create_time,remark)
SELECT 9,'沙漠','沙漠','fy_activity_category','','warning','N','0','admin',NOW(),'补充沙漠活动分类'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type='fy_activity_category' AND dict_value='沙漠');

UPDATE sys_dict_data SET dict_label='沙漠',status='0'
WHERE dict_type='fy_activity_category' AND dict_value='沙漠' AND (dict_label<>'沙漠' OR status<>'0');

-- 已启动服务执行后，失效 Redis 的 sys_dict:fy_activity_category 缓存。

-- 在长线自驾后增加短线自驾，可重复执行。
START TRANSACTION;
SET @short_drive_missing = NOT EXISTS (
    SELECT 1 FROM sys_dict_data
    WHERE dict_type = 'fy_activity_category' AND dict_value = '短线自驾'
);
UPDATE sys_dict_data SET dict_sort = dict_sort + 1
WHERE dict_type = 'fy_activity_category' AND dict_sort >= 5 AND @short_drive_missing;
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '短线自驾', '短线自驾', 'fy_activity_category', '', 'primary', 'N', '0', 'admin', NOW(), '1—3天的常规自驾路线'
WHERE @short_drive_missing;
COMMIT;

-- 执行后失效 Redis 的 sys_dict:fy_activity_category 缓存。
