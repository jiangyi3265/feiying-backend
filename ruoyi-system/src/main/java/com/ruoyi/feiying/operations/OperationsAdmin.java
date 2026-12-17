package com.ruoyi.feiying.operations;
import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OperationsAdmin {
    @org.springframework.beans.factory.annotation.Autowired private ShopOperations commerce;
    private final OperationsStore db;private final OperationsService service;
    public OperationsAdmin(OperationsStore db,OperationsService service){this.db=db;this.service=service;}
    private boolean canAdjustReferral(Map<String,Object> trip, java.time.LocalDateTime current) {
        return Arrays.asList("OPEN","FORMED").contains(text(trip,"status"))
            && trip.get("deadline")!=null && date(trip.get("deadline")).isAfter(current);
    }
    private void includeTripSettings(Map<String,Object> trip,java.time.LocalDateTime current) {
        Map<String,Object> rules=TripRules.settingsForNewBookings(trip);
        rules.remove("version");
        rules.remove(TripRules.NEW_BOOKING_REFERRAL_BPS);
        trip.putAll(rules);
        trip.put("can_adjust_referral",canAdjustReferral(trip,current));
    }
    public void updateReferralRate(long id,Map<String,Object> input,String actor) {
        check(input.keySet().equals(Set.of("version","referral_bps")),"这里只能修改邀请佣金比例");
        long version=ranged(input,"version",0,Integer.MAX_VALUE),rate=ranged(input,"referral_bps",0,10000);
        Map<String,Object> trip=db.required("select * from fy_trip where id=? for update",id);
        check(canAdjustReferral(trip,now()),"当前团期已截止或关闭，无法调整新报名的邀请佣金");
        check(number(trip,"version")==version,"团期设置已变更，请刷新后核对佣金比例");
        Map<String,Object> rules=TripRules.read(trip);
        if(rules.containsKey(TripRules.NEW_BOOKING_REFERRAL_BPS)&&number(rules,TripRules.NEW_BOOKING_REFERRAL_BPS)==rate)return;
        long previous=TripRules.value(rules,TripRules.NEW_BOOKING_REFERRAL_BPS,TripRules.value(rules,"referral_bps",0));
        rules.put(TripRules.NEW_BOOKING_REFERRAL_BPS,rate);
        db.update("update fy_trip set rules_json=?,version=version+1 where id=?",json(rules),id);
        service.audit(actor,"ADJUST_TRIP_REFERRAL",id,"新报名邀请佣金由 "+java.math.BigDecimal.valueOf(previous,2)
            +"% 调整为实付报名费的 "+java.math.BigDecimal.valueOf(rate,2)+"%，新报名固定佣金为零");
    }
    public List<Map<String,Object>> activityTrips(long activityId){
        Map<String,Object> activity = db.required("select status from fy_activity where activity_id=? and del_flag='0'", activityId);
        String occupied = "b.status in ('UNPAID','PAID','COMPLETED')";
        String totals = "select b.trip_id, count(*) booking_count, "
                + "sum(case when " + occupied + " then b.people else 0 end) reserved_people, "
                + "sum(case when " + occupied + " and b.mode='DRIVE' then b.people else 0 end) drive_reserved, "
                + "sum(case when " + occupied + " and b.mode='RIDE' then b.people else 0 end) ride_reserved "
                + "from fy_trip_booking b join fy_trip scope on scope.id=b.trip_id "
                + "where scope.activity_id=? group by b.trip_id";
        List<Map<String,Object>> trips = db.list(
                "select t.*, case when t.status='COMPLETED' then c.create_time end actual_end_at, l.name leader_name, coalesce(b.booking_count,0) booking_count, "
                + "coalesce(b.reserved_people,0) reserved_people, coalesce(b.drive_reserved,0) drive_reserved, "
                + "coalesce(b.ride_reserved,0) ride_reserved from fy_trip t left join fy_leader l on l.member_id=t.leader_id "
                + TripRules.APPROVED_COMPLETION_JOIN
                + "left join (" + totals + ") b on b.trip_id=t.id where t.activity_id=? order by t.start_at desc,t.id desc",
                activityId, activityId);
        java.time.LocalDateTime current = now();
        for (Map<String,Object> trip : trips) {
            OperationsService.applyAvailability(trip, current);
            if (!"0".equals(text(activity, "status"))) trip.put("can_book", false);
            includeTripSettings(trip,current);
        }
        return trips;
    }
    public List<Map<String,Object>> list(String kind){switch(kind){
        case "signup-refunds":return db.list("select r.*,s.signup_no,s.contact_name,s.signup_status,a.title from fy_signup_refund_request r join fy_signup s on s.signup_id=r.signup_id join fy_activity a on a.activity_id=s.activity_id order by r.id desc limit 500");
        case "discovery":return db.list("select c.*,a.title activity_title from fy_discover_content c join fy_activity a on a.activity_id=c.activity_id order by c.order_num,c.id");
        case "offers":return db.list("select o.*,p.title from fy_shop_offer o join fy_product p on p.product_id=o.product_id order by o.id desc limit 500");
        case "shop-refunds":return db.list("select r.refund_id id,r.order_id,r.refund_status status,r.amount_cents,r.reason,r.audit_remark from fy_shop_refund r order by r.refund_id desc limit 500");
        case "gifts":return db.list("select g.*,p.name from fy_member_gift g join fy_member_plan p on p.id=g.plan_id order by g.id desc limit 500");
        case "trips":return db.list("select t.*,a.title,l.name leader_name,c.create_time actual_end_at from fy_trip t join fy_activity a on a.activity_id=t.activity_id "
                +"left join fy_leader l on l.member_id=t.leader_id left join fy_trip_completion c on c.trip_id=t.id and c.status='APPROVED' order by t.id desc limit 500")
            .stream().map(t->{
                includeTripSettings(t,now());
                OperationsService.showActualEnd(t,t.get("actual_end_at"));
                return t;
            }).collect(java.util.stream.Collectors.toList());
        case "completions":return db.list("select c.*,a.title from fy_trip_completion c join fy_trip t on t.id=c.trip_id join fy_activity a on a.activity_id=t.activity_id order by c.id desc limit 500");
        case "refund-requests":return db.list("select r.*,b.booking_no,b.contact_name from fy_trip_refund_request r join fy_trip_booking b on b.id=r.booking_id order by r.id desc limit 500");
        case "rewards":return db.list("select * from fy_reward_task order by id desc limit 500");
        case "drafts":return db.list("select d.*,a.title,l.name leader_name from fy_leader_trip_draft d join fy_activity a on a.activity_id=d.activity_id join fy_leader l on l.member_id=d.member_id order by d.id desc limit 500");
        case "community":return db.list("select p.*,m.nick_name from fy_community_post p join fy_member m on m.member_id=p.member_id order by p.id desc limit 500");
        case "leaders":return db.list("select l.*,m.phone leader_phone,case when m.id_card_last4 is null or m.id_card_last4='' then '' else concat('****************',m.id_card_last4) end identity_masked,(select round(avg((experience_score+service_score+skill_score)/3),2) from fy_trip_review r where r.leader_id=l.member_id) rating from fy_leader l left join fy_member m on m.member_id=l.member_id order by l.create_time desc limit 500");
        case "proposals":return db.list("select p.*,l.name leader_name from fy_trip_proposal p join fy_leader l on l.member_id=p.member_id order by id desc limit 500");
        case "plans":return db.list("select * from fy_member_plan order by rank_no,id");
        case "stores":return db.list("select * from fy_partner_store order by id desc limit 500");
        case "bookings":return db.list("select b.id,b.booking_no,b.trip_id,b.contact_name,b.people,b.mode,b.total_cents,b.status,b.create_time,a.title from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id order by b.id desc limit 500");
        case "reviews":return db.list("select r.*,a.title from fy_trip_review r join fy_trip t on t.id=r.trip_id join fy_activity a on a.activity_id=t.activity_id order by r.id desc limit 500");
        case "payments":return db.list("select id,payment_no,member_id,kind,business_id,amount_cents,status,expires_at,paid_at from fy_business_payment order by id desc limit 500");
        case "messages":return db.list("select id,member_id,kind,title,body,push_status,attempts,error_message,create_time from fy_member_notice order by id desc limit 500");
        case "refunds":return db.list("select r.*,p.kind,p.business_id from fy_business_refund r join fy_business_payment p on p.id=r.payment_id order by r.id desc limit 500");
        case "payouts":return db.list("select p.*,m.nick_name from fy_business_payout p join fy_member m on m.member_id=p.member_id order by p.id desc limit 500");
        case "settlements":return db.list("select * from fy_trip_settlement order by trip_id desc limit 500");
        case "access":return db.list("select x.*,u.user_name,a.title from fy_trip_access x join sys_user u on u.user_id=x.user_id join fy_trip t on t.id=x.trip_id join fy_activity a on a.activity_id=t.activity_id order by x.id desc limit 500");
        case "audit":return db.list("select * from fy_operations_audit order by id desc limit 500");
        default:throw new com.ruoyi.common.exception.ServiceException("管理类别不存在",404);
    }}
    public Map<String,Object> catalog(){return map("discover_enabled",BusinessAvailability.enabled(db,"discoverEnabled"),"activities_enabled",BusinessAvailability.enabled(db,"activitiesEnabled"),"community_enabled",BusinessAvailability.enabled(db,"communityEnabled"),"mall_enabled",BusinessAvailability.enabled(db,"mallEnabled"),"withdrawal_enabled",BusinessAvailability.enabled(db,"withdrawalEnabled"),"products",db.list("select product_id,title from fy_product where del_flag='0' order by product_id desc limit 1000"),"activities",db.list("select activity_id,title from fy_activity where del_flag='0' order by activity_id desc limit 500"),"leaders",db.list("select member_id,name from fy_leader where status='APPROVED'"),"users",db.list("select user_id,user_name,nick_name from sys_user where status='0' and del_flag='0' order by user_id"),"withdraw_minimum_cents",1,"withdraw_processing_hours",service.config("withdrawProcessingHours"),"agreement",service.config("leaderAgreement"),"agreement_version",service.config("leaderAgreementVersion"));}
    public void save(String kind,Map<String,Object> b,String actor){
        if("feature-settings".equals(kind)){
            check(b.get("mall_enabled") instanceof Boolean && b.get("withdrawal_enabled") instanceof Boolean,"请明确设置商城和提现开关");
            boolean mall=flag(b,"mall_enabled"),withdrawal=flag(b,"withdrawal_enabled");
            db.update("insert into fy_operations_config(config_key,config_value) values('mallEnabled',?) on duplicate key update config_value=values(config_value)",String.valueOf(mall));
            db.update("insert into fy_operations_config(config_key,config_value) values('withdrawalEnabled',?) on duplicate key update config_value=values(config_value)",String.valueOf(withdrawal));
            for(String key:new String[]{"discover","activities","community"}) {
                String field=key+"_enabled";
                // Old management clients can still save their existing switches.
                if(b.containsKey(field)) {
                    check(b.get(field) instanceof Boolean,"请明确设置功能开放开关");
                    db.update("insert into fy_operations_config(config_key,config_value) values(?,?) on duplicate key update config_value=values(config_value)",key+"Enabled",String.valueOf(flag(b,field)));
                }
            }
            service.audit(actor,"SAVE_FEATURE_SETTINGS",0,"发现首页="+BusinessAvailability.enabled(db,"discoverEnabled")+", 商城="+mall+", 提现="+withdrawal+", 活动路线="+BusinessAvailability.enabled(db,"activitiesEnabled")+", 车友广场="+BusinessAvailability.enabled(db,"communityEnabled"));return;
        }
        if("discovery".equals(kind)){new DiscoveryContent(db).save(b);service.audit(actor,"SAVE_DISCOVERY",0,"保存首页内容");return;}
        if("offers".equals(kind)){commerce.saveOffer(b,actor);return;}else if("withdraw-settings".equals(kind)){check(b.get("minimum_cents")==null||ranged(b,"minimum_cents",1,5000000)==1,"平台不设置累计提现门槛，请刷新后台后重试");long minimum=1,hours=ranged(b,"processing_hours",1,8760);db.update("update fy_operations_config set config_value=? where config_key='withdrawMinimumCents'",String.valueOf(minimum));db.update("update fy_operations_config set config_value=? where config_key='withdrawProcessingHours'",String.valueOf(hours));
        }else if("plans".equals(kind)){String shopIds=string(b,"shop_product_ids",0,1000),gift=string(b,"gift_text",0,2000);check(shopIds.isEmpty()||shopIds.matches("[0-9]+(,[0-9]+)*"),"商城商品编号请以英文逗号分隔");long shopBps=b.get("shop_discount_bps")==null?10000:ranged(b,"shop_discount_bps",1,10000);for(String product:shopIds.split(","))if(!product.isEmpty())db.required("select product_id from fy_product where product_id=? and del_flag='0'",Long.valueOf(product));
            String name=string(b,"name",1,60),ids=string(b,"activity_ids",0,1000),benefits=string(b,"benefits",0,4000);check(ids.isEmpty()||ids.matches("[0-9]+(,[0-9]+)*"),"专享活动ID应以英文逗号分隔");for(String id:ids.split(","))if(!id.isEmpty())db.required("select activity_id from fy_activity where activity_id=? and del_flag='0'",Long.valueOf(id));
            long price=ranged(b,"price_cents",0,100000000),days=ranged(b,"valid_days",1,36500),rank=ranged(b,"rank_no",1,100),consumption=ranged(b,"consumption_cents",0,1000000000),discount=ranged(b,"discount_bps",1,10000);boolean lifetime=flag(b,"lifetime"),enabled=flag(b,"enabled");
            check(price>0||consumption>0,"请填写购买价格或消费升级门槛");
            if(b.get("id")==null)b.put("id",db.insert("insert into fy_member_plan(name,price_cents,valid_days,lifetime,rank_no,consumption_cents,discount_bps,activity_ids,benefits,enabled) values(?,?,?,?,?,?,?,?,?,?)",name,price,days,lifetime,rank,consumption,discount,ids,benefits,enabled));
            else {
                db.required("select id from fy_member_plan where id=? for update",number(b,"id"));
                // Current locking read: a normal count may use a MySQL repeatable-read
                // snapshot taken before a competing purchase released the plan lock.
                check(db.one("select id from fy_member_purchase where plan_id=? and status in ('UNPAID','PAID') limit 1 for update",number(b,"id"))==null,"已有待付款订单或已售会员权益，不可直接修改或停用套餐；请先核对待付款订单，或新建套餐");
                db.update("update fy_member_plan set name=?,price_cents=?,valid_days=?,lifetime=?,rank_no=?,consumption_cents=?,discount_bps=?,activity_ids=?,benefits=?,enabled=? where id=?",name,price,days,lifetime,rank,consumption,discount,ids,benefits,enabled,number(b,"id"));
            }
            db.update("update fy_member_plan set shop_product_ids=?,shop_discount_bps=?,gift_text=? where id=?",shopIds,shopBps,gift,number(b,"id"));
        }else if("stores".equals(kind)){String name=string(b,"name",1,100),address=string(b,"address",1,300),phone=string(b,"phone",0,30),city=string(b,"city",1,50),benefits=string(b,"benefits",1,2000);
            String image=com.ruoyi.feiying.util.MediaPath.normalize(string(b,"image",0,500),"门店封面"),hours=string(b,"opening_hours",0,100),products=string(b,"service_product_ids",0,1000);
            Double latitude=TripRules.coordinate(b,"latitude",90),longitude=TripRules.coordinate(b,"longitude",180);
            check((latitude==null)==(longitude==null),"请同时填写门店经纬度");
            check(products.isEmpty()||products.matches("[0-9]{1,18}(,[0-9]{1,18})*"),"服务商品编号请以英文逗号分隔");
            for(String product:products.split(","))if(!product.isEmpty())db.required("select product_id from fy_product where product_id=? and del_flag='0'",Long.valueOf(product));
            if(b.get("id")==null)b.put("id",db.insert("insert into fy_partner_store(name,address,phone,city,benefits,enabled) values(?,?,?,?,?,?)",name,address,phone,city,benefits,flag(b,"enabled")));
            else{check(db.update("update fy_partner_store set name=?,address=?,phone=?,city=?,benefits=?,enabled=? where id=?",name,address,phone,city,benefits,flag(b,"enabled"),number(b,"id"))==1,"门店不存在");}
            db.update("update fy_partner_store set image=?,latitude=?,longitude=?,opening_hours=?,service_product_ids=? where id=?",image,latitude,longitude,hours,products,number(b,"id"));
        }else if("access".equals(kind)){long user=ranged(b,"user_id",1,Long.MAX_VALUE),trip=ranged(b,"trip_id",1,Long.MAX_VALUE);String scope=string(b,"scope",1,30);check(Arrays.asList("INSURANCE","CUSTOMER_SERVICE").contains(scope),"请选择授权用途");db.required("select user_id from sys_user where user_id=? and status='0' and del_flag='0'",user);db.required("select id from fy_trip where id=?",trip);db.update("insert ignore into fy_trip_access(user_id,trip_id,scope) values(?,?,?)",user,trip,scope);
        }else if("agreement".equals(kind)){String content=string(b,"agreement",1,20000),version=string(b,"agreement_version",1,64);check(!"unconfigured".equals(version),"请填写新协议版本");if(!content.equals(service.config("leaderAgreement")))check(!version.equals(service.config("leaderAgreementVersion")),"修改协议时请更新版本号");db.update("update fy_operations_config set config_value=? where config_key='leaderAgreement'",content);db.update("update fy_operations_config set config_value=? where config_key='leaderAgreementVersion'",version);
        }else throw new com.ruoyi.common.exception.ServiceException("保存类别不支持");service.audit(actor,"SAVE_"+kind,0,"保存管理配置");
    }
    public void revoke(long id,String actor){db.update("delete from fy_trip_access where id=?",id);service.audit(actor,"REVOKE_ACCESS",id,"撤销团期资料授权");}
}
