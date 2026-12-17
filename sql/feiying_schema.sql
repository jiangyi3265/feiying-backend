-- ============================================================
-- 飞鹰越野 · 业务表结构（三端互通）
-- 用户端 feiying-app / 管理端 feiying-admin / 服务端 feiying-backend 共用
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 feiying < sql/feiying_schema.sql
-- ============================================================

SET NAMES utf8mb4;

-- ----------------------------
-- 1、活动表
-- ----------------------------
drop table if exists fy_activity;
create table fy_activity (
  activity_id     bigint(20)      not null auto_increment    comment '活动ID',
  title           varchar(100)    not null                   comment '活动名称',
  image           varchar(255)    default ''                 comment '封面图',
  gallery_images  text            default null               comment '详情补充图片JSON',
  category        varchar(20)     default ''                 comment '活动分类',
  date_text       varchar(50)     default ''                 comment '日期文案',
  schedule_text   text            default null               comment '团期预告（每行一期计划）',
  duration_text   varchar(50)     default ''                 comment '天数文案',
  location        varchar(50)     default ''                 comment '目的地',
  gather_place    varchar(50)     default ''                 comment '集合地点',
  route_text      varchar(200)    default ''                 comment '路线概览',
  price           decimal(10,2)   default 0.00               comment '单人价格',
  rating          decimal(2,1)    default 5.0                comment '评分',
  comment_count   int(6)          default 0                  comment '评价数',
  recruit_status  varchar(20)     default '招募中'           comment '招募状态',
  joined          int(6)          default 0                  comment '已报名人数',
  capacity        int(6)          default 0                  comment '总名额',
  is_featured     char(1)         default 'N'                comment '首页推荐（Y是 N否）',
  intro           varchar(1000)   default ''                 comment '活动介绍',
  official_article_url varchar(2048) default null             comment '公众号文章链接',
  guide_qr_image varchar(255) default null                    comment '获取路书二维码图片',
  risk_notice     mediumtext     default null               comment '风险提示正文，与草稿完整保存',
  order_num       int(4)          default 0                  comment '显示顺序',
  status          char(1)         default '0'                comment '状态（0上架 1下架）',
  del_flag        char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by       varchar(64)     default ''                 comment '创建者',
  create_time     datetime                                   comment '创建时间',
  update_by       varchar(64)     default ''                 comment '更新者',
  update_time     datetime                                   comment '更新时间',
  remark          varchar(500)    default null               comment '备注',
  primary key (activity_id),
  constraint ck_activity_numeric check (price >= 0 and rating >= 0 and rating <= 5 and joined >= 0 and capacity >= 0 and joined <= capacity)
) engine=innodb auto_increment=100 comment = '越野活动表';

-- ----------------------------
-- 2、活动行程表
-- ----------------------------
drop table if exists fy_activity_itinerary;
create table fy_activity_itinerary (
  itinerary_id    bigint(20)      not null auto_increment    comment '行程ID',
  activity_id     bigint(20)      not null                   comment '活动ID',
  day_label       varchar(20)     default ''                 comment '日期标记',
  title           varchar(100)    default ''                 comment '行程标题',
  description     varchar(500)    default ''                 comment '行程说明',
  order_num       int(4)          default 0                  comment '显示顺序',
  create_by       varchar(64)     default ''                 comment '创建者',
  create_time     datetime                                   comment '创建时间',
  update_by       varchar(64)     default ''                 comment '更新者',
  update_time     datetime                                   comment '更新时间',
  primary key (itinerary_id),
  key idx_itinerary_activity (activity_id)
) engine=innodb auto_increment=100 comment = '活动行程表';

-- ----------------------------
-- 3、活动保障表
-- ----------------------------
drop table if exists fy_activity_guarantee;
create table fy_activity_guarantee (
  guarantee_id      bigint(20)    not null auto_increment    comment '保障ID',
  activity_id       bigint(20)    not null                   comment '活动ID',
  icon              varchar(10)   default ''                 comment '图标字符',
  title             varchar(50)   default ''                 comment '保障名称',
  description       varchar(100)  default ''                 comment '简述',
  full_description  varchar(500)  default ''                 comment '详细说明',
  order_num         int(4)        default 0                  comment '显示顺序',
  create_by         varchar(64)   default ''                 comment '创建者',
  create_time       datetime                                 comment '创建时间',
  update_by         varchar(64)   default ''                 comment '更新者',
  update_time       datetime                                 comment '更新时间',
  primary key (guarantee_id),
  key idx_guarantee_activity (activity_id)
) engine=innodb auto_increment=100 comment = '活动保障表';

-- ----------------------------
-- 4、发现页种草内容
-- ----------------------------
drop table if exists fy_story;
create table fy_story (
  story_id      bigint(20)      not null auto_increment    comment '内容ID',
  title         varchar(100)    not null                   comment '标题',
  meta          varchar(100)    default ''                 comment '副标题',
  content       mediumtext                                comment '种草正文（纯文本）',
  image         varchar(255)    default ''                 comment '封面图',
  order_num     int(4)          default 0                  comment '显示顺序',
  status        char(1)         default '0'                comment '状态（0发布 1下架）',
  del_flag      char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  remark        varchar(500)    default null               comment '备注',
  primary key (story_id)
) engine=innodb auto_increment=100 comment = '发现页种草内容表';

-- ----------------------------
-- 5、商品分类
-- ----------------------------
drop table if exists fy_product_category;
create table fy_product_category (
  category_id   bigint(20)      not null auto_increment    comment '分类ID',
  label         varchar(30)     not null                   comment '分类名称',
  icon          varchar(10)     default ''                 comment '图标字符',
  order_num     int(4)          default 0                  comment '显示顺序',
  status        char(1)         default '0'                comment '状态（0正常 1停用）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  primary key (category_id)
) engine=innodb auto_increment=100 comment = '商品分类表';

-- ----------------------------
-- 6、商品表
-- ----------------------------
drop table if exists fy_product;
create table fy_product (
  product_id    bigint(20)      not null auto_increment    comment '商品ID',
  title         varchar(100)    not null                   comment '商品名称',
  image         varchar(255)    default ''                 comment '商品图',
  category      varchar(30)     default ''                 comment '分类名称',
  spec          varchar(100)    default ''                 comment '规格说明',
  price         decimal(10,2)   default 0.00               comment '价格',
  badge         varchar(20)     default ''                 comment '角标',
  order_num     int(4)          default 0                  comment '显示顺序',
  status        char(1)         default '0'                comment '状态（0上架 1下架）',
  del_flag      char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  remark        varchar(500)    default null               comment '备注',
  primary key (product_id),
  constraint ck_product_price check (price >= 0)
) engine=innodb auto_increment=100 comment = '越野装备商品表';

-- ----------------------------
-- 7、会员表（用户端账号）
-- ----------------------------
drop table if exists fy_member;
create table fy_member (
  real_name     varchar(50)     default null               comment '真实姓名',
  birthday      date            default null               comment '公历生日',
  id_card_cipher varchar(256)    default null               comment '身份证密文',
  id_card_last4 varchar(4)      default null               comment '身份证末四位',
  identity_consent_time datetime default null              comment '身份证用途确认时间',
  member_id     bigint(20)      not null auto_increment    comment '会员ID',
  open_id       varchar(64)     default ''                 comment '微信openid',
  phone         varchar(20)     default null               comment '手机号（微信一键登录的会员可为空）',
  password_hash varchar(100)    default null               comment '密码哈希（禁止返回客户端）',
  credential_version bigint   not null default 0          comment '密码重置后使旧登录失效',
  nick_name     varchar(50)     default ''                 comment '昵称',
  avatar        varchar(255)    default ''                 comment '头像',
  level_name    varchar(30)     default '探路者 Lv.1'      comment '会员等级',
  earnings      decimal(10,2)   default 0.00               comment '累计收益',
  withdrawable  decimal(10,2)   default 0.00               comment '可提现金额',
  share_count   int(8)          default 0                  comment '累计分享',
  visit_count   int(8)          default 0                  comment '邀请访客',
  convert_count int(8)          default 0                  comment '报名转化',
  status        char(1)         default '0'                comment '状态（0正常 1停用）',
  del_flag      char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  remark        varchar(500)    default null               comment '备注',
  primary key (member_id),
  unique key uk_member_phone (phone),
  constraint ck_member_numeric check (earnings >= 0 and withdrawable >= 0 and share_count >= 0 and visit_count >= 0 and convert_count >= 0)
) engine=innodb auto_increment=100 comment = '飞鹰会员表';

-- ----------------------------
-- 8、车辆档案
-- ----------------------------
drop table if exists fy_vehicle;
create table fy_vehicle (
  vehicle_id      bigint(20)    not null auto_increment    comment '车辆ID',
  member_id       bigint(20)    not null                   comment '所属会员',
  name            varchar(50)   default ''                 comment '车辆昵称',
  model           varchar(50)   default ''                 comment '车型',
  plate           varchar(30)   default ''                 comment '车牌号',
  purchase_date   varchar(30)   default ''                 comment '购车时间',
  configs         varchar(255)  default ''                 comment '改装配置（逗号分隔）',
  image           varchar(255)  default ''                 comment '车辆照片',
  completion      int(4)        default 0                  comment '档案完整度',
  is_default      char(1)       default 'N'                comment '默认车辆（Y是 N否）',
  del_flag        char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by       varchar(64)   default ''                 comment '创建者',
  create_time     datetime                                 comment '创建时间',
  update_by       varchar(64)   default ''                 comment '更新者',
  update_time     datetime                                 comment '更新时间',
  remark          varchar(500)  default null               comment '备注',
  primary key (vehicle_id),
  key idx_vehicle_member (member_id),
  constraint ck_vehicle_completion check (completion >= 0 and completion <= 100)
) engine=innodb auto_increment=100 comment = '车辆档案表';

-- ----------------------------
-- 9、改装推荐
-- ----------------------------
drop table if exists fy_vehicle_recommend;
create table fy_vehicle_recommend (
  recommend_id  bigint(20)      not null auto_increment    comment '推荐ID',
  title         varchar(100)    not null                   comment '推荐标题',
  description   varchar(500)    default ''                 comment '推荐说明',
  image         varchar(255)    default ''                 comment '配图',
  priority      varchar(20)     default '中优先级'         comment '优先级',
  product_id    bigint(20)      default null               comment '关联商品',
  order_num     int(4)          default 0                  comment '显示顺序',
  status        char(1)         default '0'                comment '状态（0启用 1停用）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  primary key (recommend_id)
) engine=innodb auto_increment=100 comment = '改装推荐表';

-- ----------------------------
-- 10、活动报名
-- ----------------------------
drop table if exists fy_signup;
create table fy_signup (
  signup_id     bigint(20)      not null auto_increment    comment '报名ID',
  signup_no     varchar(32)     default ''                 comment '报名单号',
  request_id    varchar(64)     default null               comment '客户端幂等请求ID',
  activity_id   bigint(20)      not null                   comment '活动ID',
  activity_name varchar(100)    default ''                 comment '活动名称快照',
  member_id     bigint(20)      not null                   comment '会员ID',
  vehicle_id    bigint(20)      default null               comment '报名车辆',
  contact_name  varchar(50)     default ''                 comment '联系人',
  phone         varchar(20)     default ''                 comment '联系电话',
  people_num    int(4)          default 1                  comment '参加人数（含联系人）',
  companions    text           default null               comment '同行人名单JSON，不含联系人',
  companions_version int       not null default 0         comment '名单修改版本',
  amount        decimal(10,2)   default 0.00               comment '报名金额',
  signup_status varchar(20)     default '待付款'           comment '状态',
  del_flag      char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  remark        varchar(500)    default null               comment '备注',
  primary key (signup_id),
  unique key uk_signup_no (signup_no),
  unique key uk_signup_request (request_id),
  key idx_signup_member (member_id),
  key idx_signup_activity (activity_id),
  constraint ck_signup_numeric check (people_num >= 1 and people_num <= 8 and amount >= 0)
) engine=innodb auto_increment=100 comment = '活动报名表';

-- ----------------------------
-- 11、推广客户与佣金
-- ----------------------------
drop table if exists fy_promotion_customer;
create table fy_promotion_customer (
  customer_id   bigint(20)      not null auto_increment    comment '客户ID',
  member_id     bigint(20)      not null                   comment '推广会员',
  customer_name varchar(50)     default ''                 comment '客户昵称',
  activity_id   bigint(20)      default null               comment '参与活动',
  activity_name varchar(100)    default ''                 comment '活动名称',
  image         varchar(255)    default ''                 comment '展示图',
  commission    decimal(10,2)   default 0.00               comment '佣金',
  settle_status varchar(20)     default '待结算'           comment '结算状态',
  del_flag      char(1)         default '0'                comment '删除标志（0存在 2删除）',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  remark        varchar(500)    default null               comment '备注',
  primary key (customer_id),
  key idx_promotion_member (member_id),
  constraint ck_promotion_commission check (commission >= 0)
) engine=innodb auto_increment=100 comment = '推广客户佣金表';

-- ----------------------------
-- 12、推广日统计
-- ----------------------------
drop table if exists fy_promotion_stat;
create table fy_promotion_stat (
  stat_id       bigint(20)      not null auto_increment    comment '统计ID',
  member_id     bigint(20)      not null                   comment '会员ID',
  stat_date     date            not null                   comment '统计日期',
  share_count   int(8)          default 0                  comment '分享次数',
  click_count   int(8)          default 0                  comment '点击次数',
  signup_count  int(8)          default 0                  comment '报名次数',
  create_by     varchar(64)     default ''                 comment '创建者',
  create_time   datetime                                   comment '创建时间',
  update_by     varchar(64)     default ''                 comment '更新者',
  update_time   datetime                                   comment '更新时间',
  primary key (stat_id),
  unique key uk_stat_member_date (member_id, stat_date),
  constraint ck_promotion_stat_counts check (share_count >= 0 and click_count >= 0 and signup_count >= 0)
) engine=innodb auto_increment=100 comment = '推广日统计表';

-- ----------------------------
-- 13、提现申请
-- ----------------------------
drop table if exists fy_withdraw;
create table fy_withdraw (
  withdraw_id     bigint(20)    not null auto_increment    comment '提现ID',
  request_id      varchar(64)   default null               comment '客户端幂等请求ID',
  member_id       bigint(20)    not null                   comment '会员ID',
  amount          decimal(10,2) default 0.00               comment '提现金额',
  withdraw_status varchar(20)   default '待审核'           comment '状态',
  audit_remark    varchar(255)  default ''                 comment '审核备注',
  audit_time      datetime                                 comment '审核时间',
  del_flag        char(1)       default '0'                comment '删除标志（0存在 2删除）',
  create_by       varchar(64)   default ''                 comment '创建者',
  create_time     datetime                                 comment '创建时间',
  update_by       varchar(64)   default ''                 comment '更新者',
  update_time     datetime                                 comment '更新时间',
  remark          varchar(500)  default null               comment '备注',
  primary key (withdraw_id),
  unique key uk_withdraw_request (request_id),
  key idx_withdraw_member (member_id),
  constraint ck_withdraw_amount check (amount > 0)
) engine=innodb auto_increment=100 comment = '提现申请表';

-- ----------------------------
-- 14、收藏
-- ----------------------------
drop table if exists fy_favorite;
create table fy_favorite (
  favorite_id   bigint(20)      not null auto_increment    comment '收藏ID',
  member_id     bigint(20)      not null                   comment '会员ID',
  target_type   varchar(20)     default 'activity'         comment '类型（activity/story）',
  target_id     bigint(20)      not null                   comment '目标ID',
  create_time   datetime                                   comment '创建时间',
  primary key (favorite_id),
  unique key uk_favorite (member_id, target_type, target_id)
) engine=innodb auto_increment=100 comment = '收藏表';
