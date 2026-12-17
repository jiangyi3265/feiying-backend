package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.feiying.service.MemberIdentityService;

/** Transactional application workflows. Channel outcomes enter only via the verified payment service. */
@Service
@Transactional
public class OperationsService {
    @org.springframework.beans.factory.annotation.Autowired private ShopOperations commerce;
    private final LegacySignupPayments legacy;
    private final OperationsStore db;
    private final MemberIdentityService identity;
    public OperationsService(OperationsStore db,MemberIdentityService identity){this.db=db;this.legacy=new LegacySignupPayments(db);this.identity=identity;}
    public Map<String,Object> member(long id) {
        return db.required("select member_id,nick_name,real_name,phone,withdrawable,status from fy_member where member_id=? and status='0' and del_flag='0'",id);
    }
    private void lockMember(long id){db.required("select member_id from fy_member where member_id=? and status='0' and del_flag='0' for update",id);}
    public void audit(String actor,String action,long id,String detail){db.update("insert into fy_operations_audit(actor,action,business_id,detail) values(?,?,?,?)",actor,action,id,detail);}
    public String config(String key){Map<String,Object> v=db.one("select config_value from fy_operations_config where config_key=?",key);return v==null?"":text(v,"config_value");}
    public void notice(long member,String key,String kind,String title,String body,String page){
        db.update("insert ignore into fy_member_notice(event_key,member_id,kind,title,body,page) values(?,?,?,?,?,?)",key,member,kind,title,body,page);
    }
    public List<Map<String,Object>> trips(Long activity){
        return db.list("select t.*,a.title,a.image,c.create_time actual_end_at from fy_trip t join fy_activity a on a.activity_id=t.activity_id"
                +TripRules.APPROVED_COMPLETION_JOIN+"where a.status='0' and a.del_flag='0' and (? is null or t.activity_id=?) order by case when t.status in ('OPEN','FORMED') and t.deadline>? then 0 else 1 end,t.start_at asc,t.id asc limit "+(activity==null?200:1000),activity,activity,now()).stream().map(this::progress).map(this::publicTrip).collect(Collectors.toList());
    }
    private Map<String,Object> publicTrip(Map<String,Object> t){Map<String,Object> rules=TripRules.read(t);for(String key:Arrays.asList("referral_bps","referral_fixed_cents",TripRules.NEW_BOOKING_REFERRAL_BPS))rules.remove(key);rules.put("child_bps",5000);rules.put("child_pricing","MAX_ADULT_HALF");t.put("child_cents",TripRules.childPrice(t));t.put("rules",rules);t.remove("rules_json");for(String key:Arrays.asList("settlement_bps","advance_limit_cents","referral_cash_cents","contract_text","formed_by"))t.remove(key);return t;}
    private Map<String,Object> progress(Map<String,Object> t){
        long id=number(t,"id");
        showActualEnd(t,t.get("actual_end_at"));
        t.put("paid_people",db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and status in ('PAID','COMPLETED')",id));
        t.put("reserved_people",db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and status in ('UNPAID','PAID','COMPLETED')",id));
        Map<String,Long> occupiedByMode=new HashMap<>();
        for(Map<String,Object> row:db.list("select mode,sum(people) occupied from fy_trip_booking where trip_id=? and status in ('UNPAID','PAID','COMPLETED') group by mode",id))occupiedByMode.put(text(row,"mode"),number(row,"occupied"));
        t.put("drive_reserved", occupiedByMode.getOrDefault("DRIVE",0L));
        t.put("ride_reserved", occupiedByMode.getOrDefault("RIDE",0L));
        applyAvailability(t, now());
        t.put("support",array(text(t,"support_json").isEmpty()?"[]":text(t,"support_json")));
        t.remove("support_json");return t;
    }

    static void applyAvailability(Map<String,Object> trip, LocalDateTime current) {
        long remaining = number(trip, "capacity") - number(trip, "reserved_people");
        for (String mode : Arrays.asList("DRIVE", "RIDE")) {
            String prefix = mode.toLowerCase(Locale.ROOT);
            long free = TripRules.modeCapacity(trip, mode) - number(trip, prefix + "_reserved");
            trip.put(prefix + "_remaining", Math.max(0, Math.min(remaining, free)));
        }
        boolean active = Arrays.asList("OPEN", "FORMED").contains(text(trip, "status"));
        boolean hasSpace = number(trip, "drive_remaining") > 0 || number(trip, "ride_remaining") > 0;
        trip.put("can_book", active && hasSpace && date(trip.get("deadline")).isAfter(current));
    }
    public Map<String,Object> trip(long id){
        return tripDetails(id,true);
    }
    /** Non-public queries are called only after booking ownership or assigned-leader checks. */
    private Map<String,Object> tripDetails(long id,boolean publiclyAvailable){
        Map<String,Object> t=progress(db.required("select t.*,a.title,a.image,a.status activity_status,a.del_flag activity_deleted,c.create_time actual_end_at from fy_trip t join fy_activity a on a.activity_id=t.activity_id"
                +TripRules.APPROVED_COMPLETION_JOIN+"where t.id=?"+(publiclyAvailable?" and a.status='0' and a.del_flag='0'":""),id));
        if(!"0".equals(text(t,"activity_status"))||!"0".equals(text(t,"activity_deleted")))t.put("can_book",false);
        t.remove("activity_status");t.remove("activity_deleted");
        t.put("leader",db.one("select l.member_id,l.name,experience,rescue_experience,(select round(avg((experience_score+service_score+skill_score)/3),2) from fy_trip_review r where r.leader_id=l.member_id) rating from fy_leader l where l.member_id=? and l.status='APPROVED'",t.get("leader_id")));
        t.put("reviews",db.list("select id,experience_score,service_score,skill_score,content,create_time from fy_trip_review where trip_id=? and visible=true and deleted=false order by id desc limit 50",id));
        // Commercial settlement and reward settings are internal, not part of the public trip.
        return publicTrip(t);
    }
    public List<Map<String,Object>> publicReviews(long activity){return db.list("select r.id,r.experience_score,r.service_score,r.skill_score,r.content,r.create_time from fy_trip_review r join fy_trip t on t.id=r.trip_id join fy_activity a on a.activity_id=t.activity_id where t.activity_id=? and a.status='0' and a.del_flag='0' and r.visible=true and r.deleted=false order by r.id desc limit 50",activity);}
    public Map<String,Object> saveTrip(Map<String,Object> b,String actor){
        long activity=ranged(b,"activity_id",1,Long.MAX_VALUE),leader=ranged(b,"leader_id",1,Long.MAX_VALUE);
        // Share the activity lock with deletion so a trip cannot be attached after deletion succeeds.
        db.required("select activity_id from fy_activity where activity_id=? and del_flag='0' for update",activity);
        requireLeader(leader);
        LocalDateTime start=date(b.get("start_at")).withNano(0),end=date(b.get("end_at")),deadline=date(b.get("deadline"));
        check(end.isAfter(start)&&!deadline.isAfter(start),"截止时间不得晚于出发，结束时间须晚于出发");
        long min=ranged(b,"min_people",1,10000),cap=ranged(b,"capacity",min,10000);
        long drive=ranged(b,"drive_cents",0,100000000),ride=ranged(b,"ride_cents",0,100000000);
        long bps=ranged(b,"settlement_bps",0,10000),advance=ranged(b,"advance_limit_cents",0,5000000);
        long review=ranged(b,"review_reward_cents",0,100000),coupon=ranged(b,"referral_coupon_cents",0,100000),cash=ranged(b,"referral_cash_cents",0,100000),days=ranged(b,"coupon_days",1,3650);
        String contract=string(b,"contract_text",0,20000),support=normalizeSupport(b.get("support"));
        Long id=b.get("id")==null?null:number(b,"id");
        if(id==null){
            check(deadline.isAfter(now()),"新团期报名截止时间须晚于当前时间");
            requireAvailableDeparture(activity, start);
            id=db.insert("insert into fy_trip(activity_id,leader_id,start_at,end_at,deadline,min_people,capacity,drive_cents,ride_cents,manual_allowed,settlement_bps,advance_limit_cents,review_reward_cents,referral_coupon_cents,referral_cash_cents,coupon_days,contract_text,support_json) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",activity,leader,start,end,deadline,min,cap,drive,ride,flag(b,"manual_allowed"),bps,advance,review,coupon,cash,days,contract,support);
        }else{
            Map<String,Object> old=db.required("select * from fy_trip where id=? for update",id);
            check(number(old,"version")==ranged(b,"version",0,Integer.MAX_VALUE),"团期已被修改，请刷新后重试");
            check("OPEN".equals(text(old,"status")),"已成团或结束的团期不可改报名规则");
            check(db.count("select count(*) from fy_trip_booking where trip_id=?",id)==0,"已有报名，请保留原团期规则；需要变更时新建团期");
            if (number(old, "activity_id") != activity || !date(old.get("start_at")).equals(start)) {
                requireAvailableDeparture(activity, start);
            }
            db.update("update fy_trip set activity_id=?,leader_id=?,start_at=?,end_at=?,deadline=?,min_people=?,capacity=?,drive_cents=?,ride_cents=?,manual_allowed=?,settlement_bps=?,advance_limit_cents=?,review_reward_cents=?,referral_coupon_cents=?,referral_cash_cents=?,coupon_days=?,contract_text=?,support_json=?,version=version+1 where id=?",activity,leader,start,end,deadline,min,cap,drive,ride,flag(b,"manual_allowed"),bps,advance,review,coupon,cash,days,contract,support,id);
        }
        String file=string(b,"contract_file",0,80);if(!file.isEmpty())db.required("select id from fy_private_file where id=? and member_id=0 and media_type='application/pdf'",file);
        db.update("update fy_trip set contract_file=? where id=?",file.isEmpty()?null:file,id);
        db.update("update fy_trip set rules_json=? where id=?",json(TripRules.normalize(b)),id);
        audit(actor,"SAVE_TRIP",id,"保存团期规则");return db.required("select * from fy_trip where id=?",id);
    }

    private void requireAvailableDeparture(long activity, LocalDateTime start) {
        Map<String,Object> existing = db.one("select id from fy_trip where activity_id=? and start_at=? limit 1 for update", activity, start);
        check(existing == null, "这条路线已有相同出发时间的团期，请选择已有团期进行修改。");
    }
    public Map<String,Object> saveActivityTrip(long activityId,Map<String,Object> input,String actor){
        // Keep the same activity -> trip lock order as activity editing and deletion.
        db.required("select activity_id from fy_activity where activity_id=? and del_flag='0' for update",activityId);
        Map<String,Object> body=new LinkedHashMap<>(input);
        boolean locationEdit = "GATHER_LOCATION".equals(text(body,"update_scope"));
        if(locationEdit) {
            List<String> fields = Arrays.asList("id","version","update_scope","gather_name","gather_address","gather_lat","gather_lng");
            check(body.get("id")!=null && body.keySet().containsAll(fields)
                && body.keySet().stream().allMatch(key -> fields.contains(key) || "contract_text".equals(key)), "集合点修改只支持定位和协议补充说明");
        }
        Object periods=body.remove("additional_periods");
        if(periods!=null) {
            check(periods instanceof List,"后续团期日期格式不正确");
            List<?> additions=(List<?>)periods;
            check(additions.size()<=103,"每次最多安排104期");
            if(!additions.isEmpty()) {
                check(body.get("id")==null&&!"CONTRACT_TEXT".equals(text(body,"update_scope")),"请通过新增团期安排后续日期，不能同时修改已有团期");
                body.put("activity_id",activityId);
                List<Map<String,Object>> batch=new ArrayList<>();batch.add(body);
                for(Object entry:additions) {
                    check(entry instanceof Map,"后续团期日期格式不正确");
                    Map<?,?> dates=(Map<?,?>)entry;
                    check(dates.size()==3&&dates.keySet().containsAll(Arrays.asList("start_at","end_at","deadline")),"后续团期仅允许设置出发、结束和报名截止时间");
                    Map<String,Object> next=new LinkedHashMap<>(body);
                    for(String key:Arrays.asList("start_at","end_at","deadline"))next.put(key,dates.get(key));
                    batch.add(next);
                }
                Set<LocalDateTime> seen=new HashSet<>();
                for(Map<String,Object> next:batch) {
                    for(String key:Arrays.asList("start_at","end_at","deadline"))next.put(key,date(next.get(key)).withNano(0));
                    LocalDateTime start=date(next.get("start_at"));
                    check(seen.add(start),"批量团期中有重复出发时间，请核对");
                }
                Map<String,Object> first=null;
                for(Map<String,Object> next:batch) {Map<String,Object> saved=saveTrip(next,actor);if(first==null)first=saved;}
                audit(actor,"CREATE_TRIP_SERIES",activityId,"批量发布"+batch.size()+"期，已有团期和订单不变");
                return first;
            }
        }
        if(body.get("id")!=null){
            Map<String,Object> old=db.required("select * from fy_trip where id=? for update",number(body,"id"));
            check(number(old,"activity_id")==activityId,"该团期不属于当前活动");
            if(locationEdit) {
                check(number(old,"version")==ranged(body,"version",0,Integer.MAX_VALUE),"团期已被修改，请核对最新设置；草稿仍保留");
                check(Arrays.asList("OPEN","FORMED").contains(text(old,"status")),"已结束或关闭的团期不能修改集合点");
                Map<String,Object> rules = TripRules.read(old);
                TripRules.setGatherLocation(rules,body);
                if(body.containsKey("contract_text")) {
                    String contract = string(body,"contract_text",0,20000);
                    db.update("update fy_trip set rules_json=?,contract_text=?,version=version+1 where id=?",json(rules),contract,old.get("id"));
                } else {
                    db.update("update fy_trip set rules_json=?,version=version+1 where id=?",json(rules),old.get("id"));
                }
                audit(actor,"UPDATE_TRIP_LOCATION",number(old,"id"),"修改团期集合点定位");
                return db.required("select * from fy_trip where id=?",old.get("id"));
            }
            if("CONTRACT_TEXT".equals(text(body,"update_scope"))){
                check(body.keySet().stream().allMatch(k->Arrays.asList("id","version","contract_text","update_scope").contains(k)),"协议补充说明修改不能同时改变其他团期设置");
                check(number(old,"version")==ranged(body,"version",0,Integer.MAX_VALUE),"团期已被修改，请刷新后重试；草稿仍保留");
                check(Arrays.asList("OPEN","FORMED").contains(text(old,"status")),"已结束或关闭的团期不可修改协议补充说明");
                String contract=string(body,"contract_text",0,20000);
                db.update("update fy_trip set contract_text=?,version=version+1 where id=?",contract,old.get("id"));
                audit(actor,"UPDATE_TRIP_CONTRACT_TEXT",number(old,"id"),"更新新报名的协议补充说明，已有订单合同快照不变");
                return db.required("select * from fy_trip where id=?",old.get("id"));
            }
        }
        check(!"CONTRACT_TEXT".equals(text(body,"update_scope")),"请先选择已有团期");
        body.put("activity_id",activityId);
        return saveTrip(body,actor);
    }
    private String normalizeSupport(Object value){
        List<Map<String,Object>> rows=value==null?new ArrayList<>():array(json(value));check(rows.size()<=40,"保障项目最多40项");
        List<Map<String,Object>> safe=new ArrayList<>();
        for(Map<String,Object> row:rows){String kind=string(row,"type",1,30);check(Arrays.asList("住宿","餐饮","摄影","维修","保障车辆","救援").contains(kind),"保障类型不正确");safe.add(map("type",kind,"title",string(row,"title",1,100),"description",string(row,"description",0,1000)));}
        return json(safe);
    }
    public Map<String,Object> requireLeader(long member){member(member);return db.required("select * from fy_leader where member_id=? and status='APPROVED'",member);}
    public Map<String,Object> leader(long member){
        member(member);Map<String,Object> row=db.one("select * from fy_leader where member_id=?",member);
        return map("profile",row,"agreement",config("leaderAgreement"),"agreement_version",config("leaderAgreementVersion"),"trips",db.list("select t.*,a.title,a.image,c.create_time actual_end_at from fy_trip t join fy_activity a on a.activity_id=t.activity_id"
                +TripRules.APPROVED_COMPLETION_JOIN+"where t.leader_id=? order by t.start_at desc limit 200",member).stream().map(this::progress).collect(Collectors.toList()),"proposals",db.list("select * from fy_trip_proposal where member_id=? order by id desc limit 100",member),"settlements",db.list("select * from fy_trip_settlement where member_id=? order by trip_id desc limit 100",member),"payouts",payouts(member),"rating",db.one("select count(*) review_count,round(avg(experience_score),2) experience_score,round(avg(service_score),2) service_score,round(avg(skill_score),2) skill_score from fy_trip_review where leader_id=?",member));
    }
    public void applyLeader(long member,Map<String,Object> b){
        lockMember(member);String version=config("leaderAgreementVersion");check(!version.isEmpty()&&!"unconfigured".equals(version),"领队协议尚未配置，请联系平台");
        check(flag(b,"agreed")&&version.equals(text(b,"agreement_version")),"请阅读并同意当前领队协议");
        String name=string(b,"name",2,50),experience=string(b,"experience",1,1000),rescue=string(b,"rescue_experience",1,1000),file=string(b,"license_file",1,80);
        long age=ranged(b,"age",18,80);db.required("select id from fy_private_file where id=? and member_id=?",file,member);
        Map<String,Object> old=db.one("select * from fy_leader where member_id=?",member);
        check(old==null||"REJECTED".equals(text(old,"status")),"认证已提交或已通过，无需重复申请");
        db.update("insert into fy_leader(member_id,name,age,experience,rescue_experience,license_file,agreement_version,agreement_at) values(?,?,?,?,?,?,?,now()) on duplicate key update name=values(name),age=values(age),experience=values(experience),rescue_experience=values(rescue_experience),license_file=values(license_file),agreement_version=values(agreement_version),agreement_at=now(),status='PENDING',reason=null,update_time=now()",member,name,age,experience,rescue,file,version);
    }
    public void auditLeader(long id,boolean approved,String reason,String actor){
        db.required("select member_id from fy_leader where member_id=? and status='PENDING' for update",id);
        check(approved||reason!=null&&!reason.trim().isEmpty(),"驳回须填写原因");
        db.update("update fy_leader set status=?,reason=?,update_time=now() where member_id=?",approved?"APPROVED":"REJECTED",reason,id);
        audit(actor,"LEADER_REVIEW",id,approved?"通过":reason);notice(id,"leader-review:"+id+":"+no(""),"LEADER","领队认证结果",approved?"认证已通过，可进入领队中心":"未通过："+reason,"pages/leader/index");
    }
    public Map<String,Object> submitProposal(long member,Map<String,Object> b){
        requireLeader(member);String title=string(b,"title",1,100),category=string(b,"category",1,20),intro=string(b,"intro",1,1000),route=string(b,"route_text",0,200);
        List<com.ruoyi.feiying.domain.ContentBlock> blocks=new ArrayList<>();
        if(b.get("intro_blocks")!=null){for(Map<String,Object> row:array(json(b.get("intro_blocks")))){com.ruoyi.feiying.domain.ContentBlock cb=new com.ruoyi.feiying.domain.ContentBlock();cb.setType(text(row,"type"));cb.setText(text(row,"text"));cb.setSrc(text(row,"src"));blocks.add(cb);}}
        blocks=com.ruoyi.feiying.util.ContentBlocks.normalize(blocks);
        Map<String,Object> content=map("category",category,"intro",intro,"route_text",route,"intro_blocks",blocks,"support",array(normalizeSupport(b.get("support"))));
        content.put("image",com.ruoyi.feiying.util.MediaPath.normalize(text(b,"image"),"行程封面"));
        List<String> gallery=new ArrayList<>();
        if(b.get("gallery_images")!=null){check(b.get("gallery_images") instanceof List,"行程图片格式不正确");for(Object image:(List<?>)b.get("gallery_images")){check(image instanceof String,"行程图片格式不正确");String path=com.ruoyi.feiying.util.MediaPath.normalize((String)image,"行程图片");if(!path.isEmpty()&&!gallery.contains(path))gallery.add(path);}}
        check(gallery.size()<=8,"行程相册最多8张图片");content.put("gallery_images",gallery);
        content.put("duration_text",string(b,"duration_text",0,50));
        List<Map<String,Object>> itinerary=new ArrayList<>();
        if(b.get("itinerary")!=null){for(Map<String,Object> day:array(json(b.get("itinerary"))))itinerary.add(map("day_label",string(day,"day_label",1,30),"title",string(day,"title",1,100),"description",string(day,"description",0,1000)));}
        check(itinerary.size()<=30,"详细行程最多30天");content.put("itinerary",itinerary);
        long id=db.insert("insert into fy_trip_proposal(member_id,title,content_json) values(?,?,?)",member,title,json(content));return map("id",id);
    }
    public void auditProposal(long id,boolean approved,String reason,String actor){
        Map<String,Object> p=db.required("select * from fy_trip_proposal where id=? for update",id);check("PENDING".equals(text(p,"status")),"投稿已处理");
        Long activity=null;
        if(approved){Map<String,Object> c=object(text(p,"content_json"));
            activity=db.insert("insert into fy_activity(title,category,intro,route_text,intro_blocks,status,capacity,joined,price,recruit_status,create_by,create_time) values(?,?,?,?,?,'0',0,0,0,'已结束',?,now())",p.get("title"),c.get("category"),c.get("intro"),c.get("route_text"),json(c.get("intro_blocks")),actor);
            db.update("update fy_activity set image=?,gallery_images=?,duration_text=? where activity_id=?",text(c,"image"),json(c.getOrDefault("gallery_images",Collections.emptyList())),text(c,"duration_text"),activity);
            int dayOrder=0;
            for(Map<String,Object> day:array(json(c.getOrDefault("itinerary",Collections.emptyList()))))db.insert("insert into fy_activity_itinerary(activity_id,day_label,title,description,order_num,create_by,create_time) values(?,?,?,?,?,?,now())",activity,day.get("day_label"),day.get("title"),day.get("description"),dayOrder++,actor);
        }else check(reason!=null&&!reason.trim().isEmpty(),"请填写驳回原因");
        db.update("update fy_trip_proposal set status=?,activity_id=?,reason=?,version=version+1 where id=?",approved?"APPROVED":"REJECTED",activity,reason,id);
        audit(actor,"PROPOSAL_REVIEW",id,approved?"通过并生成活动":"驳回："+reason);
        notice(number(p,"member_id"),"proposal:"+id,"LEADER","行程审核结果",approved?"行程已通过，平台配置团期后开放报名":"行程未通过："+reason,"pages/leader/index");
    }
    public List<Map<String,Object>> bookingParticipants(long member){return new BookingParticipants(db,identity).list(member);}
    private List<Map<String,Object>> roster(long member,Object raw){
        List<Map<String,Object>> input=new BookingParticipants(db,identity).resolve(member,raw);check(!input.isEmpty()&&input.size()<=8,"请逐人添加1至8位实际参加人");
        List<Map<String,Object>> safe=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(Map<String,Object> person:input){String name=string(person,"name",2,50),id=string(person,"id_card",18,18).toUpperCase(Locale.ROOT),relation=string(person,"relation",1,20);
            check(Arrays.asList("本人","配偶","子女","长辈","副驾","朋友","其他").contains(relation),"请选择同行关系");
            String birthday=MemberIdentityService.validateIdCard(id);check(ids.add(id),"参加人身份证不能重复");check(flag(person,"consent"),"请确认本人或监护人同意使用保险资料");
            safe.add(map("name",name,"id_card",id,"birthday",birthday,"relation",relation,"consented_at",now().toString()));}
        return safe;
    }
    private String digest(String value){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format("%02x",b));return s.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    void rememberOwnIdentity(long member,List<Map<String,Object>> people){
        List<Map<String,Object>> own=people.stream().filter(p->"本人".equals(text(p,"relation"))).collect(Collectors.toList());
        if(own.size()!=1)return;
        Map<String,Object> person=own.get(0);
        if(text(person,"consented_at").isEmpty())return;
        String name=text(person,"name"),number=text(person,"id_card"),birthday=MemberIdentityService.validateIdCard(number);
        // Only fill an empty account identity from the explicitly identified account owner.
        // Other participants, or an existing different identity/name, never replace this account.
        db.update("update fy_member set real_name=?,id_card_cipher=?,id_card_last4=?,birthday=?,identity_consent_time=?,update_by=?,update_time=? where member_id=? and del_flag='0' and coalesce(id_card_cipher,'')='' and (coalesce(real_name,'')='' or real_name=?)",name,identity.encrypt(number),number.substring(14),birthday,date(person.get("consented_at")),"booking-self",now(),member,name);
    }
    public Map<String,Object> createBooking(long member,Map<String,Object> b){
        long tripId=ranged(b,"trip_id",1,Long.MAX_VALUE);Map<String,Object> t=db.required("select * from fy_trip where id=? for update",tripId);lockMember(member);
        String request=string(b,"request_id",8,64),mode=string(b,"mode",1,16);
        Map<String,Object> existing=db.one("select * from fy_trip_booking where member_id=? and request_id=?",member,request);
        if(existing!=null){
            List<Map<String,Object>> retry=roster(member,b.get("people")),saved=array(identity.decrypt(text(existing,"roster_cipher")));
            for(Map<String,Object> row:retry){row.remove("consented_at");row.remove("price_cents");row.remove("child");}for(Map<String,Object> row:saved){row.remove("consented_at");row.remove("price_cents");row.remove("child");}
            check(number(existing,"trip_id")==tripId&&mode.equals(text(existing,"mode"))&&text(existing,"contact_name").equals(text(b,"contact_name"))&&text(existing,"phone").equals(text(b,"phone"))&&retry.equals(saved)&&text(existing,"vehicle_id").equals("DRIVE".equals(mode)?text(b,"vehicle_id"):"")&&text(existing,"coupon_id").equals(text(b,"coupon_id")),"重复提交内容不一致，请刷新后重试");return booking(member,number(existing,"id"));}
        check(Arrays.asList("OPEN","FORMED").contains(text(t,"status"))&&date(t.get("deadline")).isAfter(now()),"该团期已停止报名");
        db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'",t.get("activity_id"));
        check(Arrays.asList("DRIVE","RIDE").contains(mode),"请选择自驾或拼车");
        Long vehicle=null;if("DRIVE".equals(mode)){vehicle=ranged(b,"vehicle_id",1,Long.MAX_VALUE);db.required("select vehicle_id from fy_vehicle where vehicle_id=? and member_id=? and del_flag='0'",vehicle,member);}
        String key=member+":"+tripId+":"+(vehicle==null?"RIDE":vehicle);
        Map<String,Object> active=db.one("select id from fy_trip_booking where active_key=?",key);check(active==null,"该车辆或拼车人员已有报名，请在我的团期报名中查看");
        List<Map<String,Object>> people=roster(member,b.get("people"));
        long occupied=db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and status in ('UNPAID','PAID','COMPLETED')",tripId);
        long modeOccupied=db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and mode=? and status in ('UNPAID','PAID','COMPLETED')",tripId,mode);
        TripRules.requireCapacity(t,mode,people.size(),occupied,modeOccupied);
        String name=string(b,"contact_name",2,50),phone=string(b,"phone",11,11);check(phone.matches("1[3-9]\\d{9}"),"请填写正确的手机号");
        long unit=number(t,"DRIVE".equals(mode)?"drive_cents":"ride_cents"),couponAmount=0;Long couponId=null;
        if(b.get("coupon_id")!=null){couponId=ranged(b,"coupon_id",1,Long.MAX_VALUE);Map<String,Object> c=db.required("select * from fy_member_coupon where id=? and member_id=? for update",couponId,member);check("AVAILABLE".equals(text(c,"status"))&&date(c.get("expires_at")).isAfter(now()),"优惠券不可用或已过期");couponAmount=number(c,"amount_cents");}
        long gross=TripRules.gross(unit,people,t),total=discounted(gross,discount(member,number(t,"activity_id")),couponAmount);
        Long referrer = null;
        if (b.get("referrer_id") != null) {
            long candidate = number(b, "referrer_id");
            if (candidate != member && db.count("select count(*) from fy_share_visit where referrer_id=? and visitor_id=? and activity_id=?",
                    candidate, member, t.get("activity_id")) > 0) {
                referrer = candidate;
            }
        }
        String contract=text(t,"contract_text");LocalDateTime expires=now().plusMinutes(30);if(expires.isAfter(date(t.get("deadline"))))expires=date(t.get("deadline"));
        long id=db.insert("insert into fy_trip_booking(booking_no,request_id,member_id,trip_id,vehicle_id,mode,contact_name,phone,people,roster_cipher,unit_cents,gross_cents,discount_cents,total_cents,coupon_id,referrer_id,active_key,expires_at,contract_snapshot,contract_hash) values(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",no("TB"),request,member,tripId,vehicle,mode,name,phone,people.size(),identity.encrypt(json(people)),unit,gross,gross-total,total,couponId,referrer,key,expires,contract,digest(contract));
        db.update("update fy_trip_booking set contract_file=?,contract_hash=?,rules_snapshot=? where id=?",t.get("contract_file"),digest(contract+":"+text(t,"contract_file")),json(TripRules.bookingRules(t)),id);
        if(couponId!=null)db.update("update fy_member_coupon set status='LOCKED',booking_id=? where id=?",id,couponId);
        newPayment(member,"BOOKING",id,total,expires);
        notice(member,"booking:"+id,"CONTRACT","报名资料已保存",contract.isEmpty()&&text(t,"contract_file").isEmpty()?"请在报名详情核对信息并完成付款":"请查看本次活动合同并完成付款","pages/trip/booking?id="+id);
        if(total==0&&contract.isEmpty()&&text(t,"contract_file").isEmpty())recordFreePayment("BOOKING",id);
        rememberOwnIdentity(member,people);
        return booking(member,id);
    }
    public void scheduleReward(long member,long booking,String kind,long amount,long hours,boolean manual){
        if(amount<=0)return;
        String key=kind.toLowerCase(Locale.ROOT)+":"+booking;
        db.update("insert ignore into fy_reward_task(event_key,member_id,booking_id,kind,amount_cents,status,due_at) values(?,?,?,?,?,?,?)",key,member,booking,kind,amount,manual?"REVIEW":"PENDING",now().plusHours(hours));
    }
    private long discounted(long gross,int bps,long coupon){return coupon>0?Math.max(0,gross-coupon):(gross*bps+5000)/10000;}
    public Map<String,Object> editBooking(long member,long id,Map<String,Object> input){
        Map<String,Object> initial=db.required("select trip_id from fy_trip_booking where id=? and member_id=?",id,member);
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",initial.get("trip_id"));lockMember(member);
        Map<String,Object> b=db.required("select * from fy_trip_booking where id=? and member_id=? for update",id,member);
        Map<String,Object> pay=db.required("select * from fy_business_payment where kind='BOOKING' and business_id=? for update",id);
        check("UNPAID".equals(text(b,"status"))&&"UNPAID".equals(text(pay,"status"))&&date(b.get("expires_at")).isAfter(now()),"仅未发起支付且未过期的报名可修改；已发起支付请先核对或取消原单");
        check(number(b,"version")==number(input,"version"),"报名已更新，请刷新后编辑");
        check(Arrays.asList("OPEN","FORMED").contains(text(t,"status"))&&date(t.get("deadline")).isAfter(now()),"报名已截止");
        List<Map<String,Object>> original=array(identity.decrypt(text(b,"roster_cipher"))),incoming=array(json(input.get("people")));
        for(Map<String,Object> person:incoming)if(text(person,"id_card").isEmpty()&&person.get("keep_index")!=null){int index=(int)ranged(person,"keep_index",0,original.size()-1);person.put("id_card",original.get(index).get("id_card"));}
        List<Map<String,Object>> people=roster(member,incoming);
        long occupied=db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and id<>? and status in ('UNPAID','PAID','COMPLETED')",t.get("id"),id);
        long modeOccupied=db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and id<>? and mode=? and status in ('UNPAID','PAID','COMPLETED')",t.get("id"),id,text(b,"mode"));
        TripRules.requireCapacity(t,text(b,"mode"),people.size(),occupied,modeOccupied);
        String contact=string(input,"contact_name",2,50),phone=string(input,"phone",11,11);check(phone.matches("1[3-9]\\d{9}"),"请填写正确的手机号");
        long coupon=b.get("coupon_id")==null?0:db.count("select amount_cents from fy_member_coupon where id=? and member_id=? and booking_id=? and status='LOCKED'",b.get("coupon_id"),member,id);
        long gross=TripRules.grossForBooking(number(b,"unit_cents"),people,t,text(b,"rules_snapshot").isEmpty()?new LinkedHashMap<>():object(text(b,"rules_snapshot"))),total=discounted(gross,discount(member,number(t,"activity_id")),coupon);
        db.update("update fy_trip_booking set contact_name=?,phone=?,people=?,roster_cipher=?,gross_cents=?,discount_cents=?,total_cents=?,version=version+1 where id=?",contact,phone,people.size(),identity.encrypt(json(people)),gross,gross-total,total,id);
        db.update("update fy_business_payment set amount_cents=? where id=?",total,pay.get("id"));
        if(total==0&&contractAcknowledged(b))recordFreePayment("BOOKING",id);
        rememberOwnIdentity(member,people);
        audit("member:"+member,"EDIT_BOOKING",id,"更新待付款人员及金额");return booking(member,id);
    }
    private void newPayment(long member,String kind,long id,long amount,LocalDateTime expires){db.update("insert into fy_business_payment(payment_no,member_id,kind,business_id,amount_cents,expires_at) values(?,?,?,?,?,?)",no("FY"),member,kind,id,amount,expires);}
    public void balancePayment(long member,String kind,long id){
        if("SHOP".equals(kind))BusinessAvailability.requireMall(db);
        check(Arrays.asList("BOOKING","MEMBERSHIP","SHOP").contains(kind),"支付类型不支持");
        if("BOOKING".equals(kind)){Map<String,Object> order=db.required("select trip_id from fy_trip_booking where id=? and member_id=?",id,member);db.required("select id from fy_trip where id=? for update",order.get("trip_id"));}
        Map<String,Object> p=db.required("select * from fy_business_payment where member_id=? and kind=? and business_id=? for update",member,kind,id);lockMember(member);
        if("PAID".equals(text(p,"status"))&&text(p,"transaction_id").equals("BAL_"+p.get("id")))return;
        check("UNPAID".equals(text(p,"status"))&&date(p.get("expires_at")).isAfter(now()),"当前订单不可用余额支付；已发起微信支付时请先核对订单状态");
        if("BOOKING".equals(kind))requireBookingContract(member,id);
        long cents=number(p,"amount_cents");check(db.update("update fy_member set withdrawable=withdrawable-? where member_id=? and withdrawable>=?",BigDecimal.valueOf(cents,2),member,BigDecimal.valueOf(cents,2))==1,"可用余额不足");
        db.update("insert into fy_wallet_ledger(event_key,member_id,delta_cents,kind,business_id) values(?,?,?,'BALANCE_PAYMENT',?)","balance-pay:"+p.get("id"),member,-cents,p.get("id"));
        paid(text(p,"payment_no"),"BAL_"+p.get("id"),cents);
    }
    public void balanceRefund(long refund){
        Map<String,Object> r=db.required("select * from fy_business_refund where id=? for update",refund);if("SUCCESS".equals(text(r,"status")))return;
        Map<String,Object> p=db.required("select * from fy_business_payment where id=? for update",r.get("payment_id"));check(text(p,"transaction_id").equals("BAL_"+p.get("id")),"非余额支付不可退至余额");lockMember(number(p,"member_id"));
        if(db.update("insert ignore into fy_wallet_ledger(event_key,member_id,delta_cents,kind,business_id) values(?,?,?,'BALANCE_REFUND',?)","balance-refund:"+r.get("id"),p.get("member_id"),r.get("amount_cents"),r.get("id"))>0)db.update("update fy_member set withdrawable=withdrawable+? where member_id=?",BigDecimal.valueOf(number(r,"amount_cents"),2),p.get("member_id"));
        refunded(text(r,"refund_no"),"BAL_REFUND_"+r.get("id"),number(r,"amount_cents"));
    }
    private void recordFreePayment(String kind,long id){Map<String,Object> p=db.required("select * from fy_business_payment where kind=? and business_id=? for update",kind,id);check(number(p,"amount_cents")==0,"非零订单不能免付");paid(text(p,"payment_no"),"FREE_"+p.get("id"),0);}
    public List<Map<String,Object>> bookings(long member){return bookings(member,"ALL");}
    public List<Map<String,Object>> bookings(long member,String status){member(member);check(Arrays.asList("ALL","UNPAID","PAID","COMPLETED","CANCELLED","REFUNDING","REFUNDED").contains(status),"报名状态不支持");return db.list("select b.id,b.booking_no,b.trip_id,b.mode,b.people,b.total_cents,b.status,b.create_time,a.title,t.start_at,t.status trip_status from fy_trip_booking b join fy_trip t on t.id=b.trip_id join fy_activity a on a.activity_id=t.activity_id where b.member_id=? and (?='ALL' or b.status=?) order by b.id desc limit 200",member,status,status);}

    public Map<String,Object> booking(long member,long id){
        member(member);Map<String,Object> b=db.required("select * from fy_trip_booking where id=? and member_id=?",id,member);
        b.put("people_detail",maskedRoster(text(b,"roster_cipher")));b.remove("roster_cipher");b.remove("active_key");
        Map<String,Object> orderRules=text(b,"rules_snapshot").isEmpty()?new LinkedHashMap<>():object(text(b,"rules_snapshot"));
        orderRules.remove(TripRules.NEW_BOOKING_REFERRAL_BPS);
        b.put("rules",orderRules);b.remove("rules_snapshot");b.put("refund_request",db.one("select * from fy_trip_refund_request where booking_id=?",id));b.put("rewards",db.list("select kind,amount_cents,status,due_at,reason from fy_reward_task where booking_id=? and member_id=?",id,member));
        b.put("cancel_request",db.one("select * from fy_trip_cancel_request where booking_id=?",id));
        b.put("trip",tripDetails(number(b,"trip_id"),false));b.put("payment",db.one("select id,payment_no,status,amount_cents,paid_at from fy_business_payment where kind='BOOKING' and business_id=?",id));
        b.put("refund",db.one("select r.refund_no,r.status,r.amount_cents,r.error_message from fy_business_refund r join fy_business_payment p on p.id=r.payment_id where p.kind='BOOKING' and p.business_id=?",id));
        Map<String,Object> refundRules=(Map<String,Object>)b.get("rules"),tripInfo=(Map<String,Object>)b.get("trip"),cancel=(Map<String,Object>)b.get("cancel_request");
        LocalDateTime quoteTime=cancel==null?now():date(cancel.get("create_time"));
        long fee=TripRules.refundFee(refundRules,number(b,"total_cents"),TripRules.refundDeparture(refundRules,tripInfo),quoteTime);
        b.put("refund_quote",map("fee_cents",fee,"amount_cents",number(b,"total_cents")-fee,"calculated_at",quoteTime.toString(),"locked",cancel!=null));
        b.put("review",db.one("select id,experience_score,service_score,skill_score,content from fy_trip_review where booking_id=?",id));return b;
    }
    private List<Map<String,Object>> maskedRoster(String encrypted){List<Map<String,Object>> people=array(identity.decrypt(encrypted));for(Map<String,Object> p:people){String id=text(p,"id_card");p.remove("id_card");p.remove("consented_at");p.put("id_card_masked","**************"+id.substring(14));}return people;}
    private boolean contractAcknowledged(Map<String,Object> booking){
        return (text(booking,"contract_snapshot").isEmpty()&&text(booking,"contract_file").isEmpty())||booking.get("acknowledged_at")!=null;
    }
    /** Enforce the same contract prerequisite for every payment entry point. */
    public void requireBookingContract(long member,long id){
        Map<String,Object> booking=db.required("select * from fy_trip_booking where id=? and member_id=?",id,member);
        check(contractAcknowledged(booking),"请先阅读并确认本次活动合同");
    }
    public void acknowledge(long member,long id,String hash){
        member(member);Map<String,Object> first=db.required("select trip_id from fy_trip_booking where id=? and member_id=?",id,member);
        Map<String,Object> trip=db.required("select * from fy_trip where id=? for update",first.get("trip_id"));
        Map<String,Object> b=db.required("select * from fy_trip_booking where id=? and member_id=? for update",id,member);
        check(hash.equals(text(b,"contract_hash")),"合同内容已变化，请刷新核对");check(!text(b,"contract_snapshot").isEmpty()||!text(b,"contract_file").isEmpty(),"该报名尚无合同");
        boolean completeFree="UNPAID".equals(text(b,"status"))&&number(b,"total_cents")==0;
        if(completeFree)check(date(b.get("expires_at")).isAfter(now())&&date(trip.get("deadline")).isAfter(now())&&Arrays.asList("OPEN","FORMED").contains(text(trip,"status")),"报名已过期或团期已关闭，请重新报名");
        db.update("update fy_trip_booking set acknowledged_at=coalesce(acknowledged_at,now()) where id=?",id);audit("member:"+member,"CONTRACT_ACKNOWLEDGED",id,"已读确认，不代表电子签章");
        if(completeFree)recordFreePayment("BOOKING",id);
    }
    public Map<String,Object> signupPayment(long member,long id){member(member);return legacy.status(member,id);}
    public Map<String,Object> requestSignupRefund(long member,long id,Map<String,Object> body){member(member);return new LegacySignupRefunds(db).request(member,id,body);}
    public void reviewSignupRefund(long id,boolean approve,String reason,String actor){new LegacySignupRefunds(db).review(id,approve,reason,actor);}
    public void paid(String no,String transaction,long cents){
        legacy.lockPayment(no);
        Map<String,Object> p=db.required("select * from fy_business_payment where payment_no=? for update",no);
        check(number(p,"amount_cents")==cents,"支付金额不一致");
        if("PAID".equals(text(p,"status"))){check(transaction.equals(text(p,"transaction_id")),"支付交易号冲突");return;}
        check(Arrays.asList("UNPAID","CREATING","READY","CLOSED").contains(text(p,"status")),"支付状态异常");
        db.update("update fy_business_payment set status='PAID',transaction_id=?,paid_at=now() where id=?",transaction,p.get("id"));
        if("BOOKING".equals(text(p,"kind"))){
            Map<String,Object> b=db.required("select * from fy_trip_booking where id=? for update",p.get("business_id"));Map<String,Object> t=db.required("select * from fy_trip where id=? for update",b.get("trip_id"));
            if(!"UNPAID".equals(text(b,"status"))||Arrays.asList("FAILED","COMPLETED").contains(text(t,"status"))){queueRefund(p,"团期已停止或订单已关闭，退回付款");return;}
            db.update("update fy_trip_booking set status='PAID',version=version+1 where id=?",b.get("id"));
            if(b.get("coupon_id")!=null)db.update("update fy_member_coupon set status='USED' where id=? and booking_id=?",b.get("coupon_id"),b.get("id"));
            form(number(t,"id"),null,null,false);notice(number(b,"member_id"),"paid:"+b.get("id"),"PAYMENT","报名付款成功","可在报名详情查看成团进度","pages/trip/booking?id="+b.get("id"));
            if("FORMED".equals(text(t,"status")))notice(number(b,"member_id"),"formed:"+b.get("id"),"FORMED","活动已成团","请等待领队确认接团及客服通知","pages/trip/booking?id="+b.get("id"));
        }else if("MEMBERSHIP".equals(text(p,"kind"))){
            lockMember(number(p,"member_id"));
            Map<String,Object> initial=db.required("select plan_id from fy_member_purchase where id=?",p.get("business_id"));
            // Match purchase/admin lock order: plan first, then its purchase row.
            Map<String,Object> plan=db.required("select enabled from fy_member_plan where id=? for update",initial.get("plan_id"));
            Map<String,Object> purchase=db.required("select * from fy_member_purchase where id=? for update",p.get("business_id"));
            if(!"UNPAID".equals(text(purchase,"status"))||!flag(plan,"enabled")){
                db.update("update fy_member_purchase set status='CANCELLED' where id=? and status='UNPAID'",purchase.get("id"));
                queueRefund(p,"会员订单已取消或套餐已停用，退回付款");
                notice(number(p,"member_id"),"membership-refund:"+purchase.get("id"),"REFUND","会员费用退款处理中","订单已取消或套餐已停用，费用将按原支付渠道退回","pages/member/benefits");
                return;
            }
            LocalDateTime until=now().plusDays(number(purchase,"valid_days"));
            Map<String,Object> latest=db.one("select max(expires_at) expires_at from fy_member_purchase where member_id=? and plan_id=? and status='PAID'",purchase.get("member_id"),purchase.get("plan_id"));
            if(latest!=null&&latest.get("expires_at")!=null&&date(latest.get("expires_at")).isAfter(now()))until=date(latest.get("expires_at")).plusDays(number(purchase,"valid_days"));
            db.update("update fy_member_purchase set status='PAID',expires_at=? where id=?",flag(purchase,"lifetime")?null:until,purchase.get("id"));
            notice(number(p,"member_id"),"membership:"+purchase.get("id"),"MEMBERSHIP","会员开通成功","会员权益已生效，可在会员特权查看","pages/member/benefits");
        }else if("SIGNUP".equals(text(p,"kind"))){
            if(!legacy.received(p)){queueRefund(p,"报名已取消，退回迟到付款");return;}
            notice(number(p,"member_id"),"signup-paid:"+p.get("business_id"),"PAYMENT","报名付款成功","可在报名详情查看付款结果","pages/signup/detail?id="+p.get("business_id"));
        }else if("SHOP".equals(text(p,"kind"))){commerce.received(p,transaction);}else throw new ServiceException("支付业务类型不支持");
    }
    public void form(long id,Long leader,String reason,boolean manual){
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",id);
        if(leader!=null){requireLeader(leader);check(number(t,"leader_id")==leader,"不能操作其他领队团期");}
        if("FORMED".equals(text(t,"status")))return;
        check("OPEN".equals(text(t,"status")),"该团期不能成团");
        long paid=db.count("select coalesce(sum(people),0) from fy_trip_booking where trip_id=? and status='PAID'",id);
        if(manual){check(flag(t,"manual_allowed")&&paid>0,"该团期未授权手动成团或尚无付款报名");check(reason!=null&&reason.trim().length()>=2&&reason.length()<=200,"请填写手动成团原因");}
        else if(paid<number(t,"min_people"))return;
        db.update("update fy_trip set status='FORMED',formed_at=now(),formed_by=?,version=version+1 where id=?",manual?"leader:"+leader:"automatic",id);
        audit(manual?"leader:"+leader:"system","FORM_TRIP",id,manual?reason:"达到已付款人数门槛");
        for(Map<String,Object> b:db.list("select id,member_id from fy_trip_booking where trip_id=? and status='PAID'",id))notice(number(b,"member_id"),"formed:"+b.get("id"),"FORMED","活动已成团","请等待领队确认接团，出行前请留意客服通知","pages/trip/booking?id="+b.get("id"));
        notice(number(t,"leader_id"),"assigned:"+id,"LEADER","团期已成团，请确认接团","请核对名单和保障安排，联系平台客服完成出行对接","pages/leader/trip?id="+id);
    }
    public void failTrip(long id){
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",id);if(!"OPEN".equals(text(t,"status"))||date(t.get("deadline")).isAfter(now()))return;
        form(id,null,null,false);t=db.required("select * from fy_trip where id=?",id);if(!"OPEN".equals(text(t,"status")))return;
        db.update("update fy_trip set status='FAILED',version=version+1 where id=?",id);
        for(Map<String,Object> b:db.list("select * from fy_trip_booking where trip_id=? and status='PAID'",id))queueRefund(db.required("select * from fy_business_payment where kind='BOOKING' and business_id=? for update",b.get("id")),"截止时间未成团");
        audit("system","TRIP_FAILED",id,"已生成原路退款任务");
    }
    private void queueRefund(Map<String,Object> p,String reason){
        db.update("insert ignore into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",no("RF"),p.get("id"),p.get("amount_cents"),reason);
        if("BOOKING".equals(text(p,"kind"))){db.update("update fy_trip_refund_request set status='SUPERSEDED',review_reason='已转为未成团全额退款',reviewed_at=now() where booking_id=? and status='PENDING'",p.get("business_id"));db.update("update fy_trip_booking set status='REFUNDING',active_key=null where id=?",p.get("business_id"));notice(number(p,"member_id"),"refund-queued:"+p.get("id"),"REFUND","报名退款处理中",reason,"pages/trip/booking?id="+p.get("business_id"));}
    }
    public void refunded(String no,String channel,long cents){
        Map<String,Object> first=db.required("select payment_id from fy_business_refund where refund_no=?",no);legacy.lockPayment(number(first,"payment_id"));
        Map<String,Object> r=db.required("select * from fy_business_refund where refund_no=? for update",no);check(number(r,"amount_cents")==cents,"退款金额不一致");if("SUCCESS".equals(text(r,"status")))return;
        Map<String,Object> p=db.required("select * from fy_business_payment where id=? for update",r.get("payment_id"));
        db.update("update fy_business_refund set status='SUCCESS',channel_id=?,error_message=null,update_time=now() where id=?",channel,r.get("id"));
        if("BOOKING".equals(text(p,"kind"))){Map<String,Object> b=db.required("select * from fy_trip_booking where id=? for update",p.get("business_id"));db.update("update fy_trip_booking set status='REFUNDED',active_key=null where id=?",b.get("id"));releaseCoupon(b);notice(number(p,"member_id"),"refunded:"+r.get("id"),"REFUND","报名费已退回","退款渠道已确认成功，请留意原支付账户","pages/trip/booking?id="+b.get("id"));}else if("SHOP".equals(text(p,"kind")))commerce.refunded(p,channel);else if("SIGNUP".equals(text(p,"kind")))legacy.refunded(p);
        else if("MEMBERSHIP".equals(text(p,"kind")))notice(number(p,"member_id"),"membership-refunded:"+r.get("id"),"REFUND","会员费用已退回",text(p,"transaction_id").startsWith("BAL_")?"费用已退回账户余额，可在余额明细查看":"退款渠道已确认成功，请留意原支付账户","pages/member/benefits");
    }
    private void releaseCoupon(Map<String,Object> b){if(b.get("coupon_id")!=null)db.update("update fy_member_coupon set status=if(expires_at>now(),'AVAILABLE','EXPIRED'),booking_id=null where id=? and booking_id=? and status in ('LOCKED','USED')",b.get("coupon_id"),b.get("id"));}
    public void cancelClosedPayment(long paymentId){
        legacy.lockPayment(paymentId);
        Map<String,Object> p=db.required("select * from fy_business_payment where id=? for update",paymentId);check(!"PAID".equals(text(p,"status")),"订单已付款，不能取消待付款记录");
        db.update("update fy_business_payment set status='CLOSED' where id=?",paymentId);
        if("BOOKING".equals(text(p,"kind"))){Map<String,Object> b=db.required("select * from fy_trip_booking where id=? for update",p.get("business_id"));if("UNPAID".equals(text(b,"status"))){db.update("update fy_trip_booking set status='CANCELLED',active_key=null where id=?",b.get("id"));releaseCoupon(b);}}
        else if("SIGNUP".equals(text(p,"kind")))legacy.closed(p);
        else if("SHOP".equals(text(p,"kind")))commerce.closed(number(p,"business_id"));
        else db.update("update fy_member_purchase set status='CANCELLED' where id=? and status='UNPAID'",p.get("business_id"));
    }
    public void completeTrip(long id,Long leader,String actor){
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",id);if(leader!=null){requireLeader(leader);check(number(t,"leader_id")==leader,"无权结束其他团期");}
        if("COMPLETED".equals(text(t,"status")))return;
        check("FORMED".equals(text(t,"status")),"仅已成团的行程可以完成");
        Map<String,Object> submission=db.one("select leader_id,status,create_time from fy_trip_completion where trip_id=? for update",id);
        check(submission!=null,"请先由领队提交结束地点和行程照片");
        check("APPROVED".equals(text(submission,"status")),"请先通过结束审核");
        check(number(submission,"leader_id")==number(t,"leader_id"),"领队已变更，请驳回后由当前领队重新提交");
        LocalDateTime endedAt=date(submission.get("create_time"));
        check(!endedAt.isBefore(date(t.get("start_at")))&&!endedAt.isAfter(now()),"提交时间与出发时间不符，请核对团期");
        check(db.count("select count(*) from fy_trip_refund_request r join fy_trip_booking b on b.id=r.booking_id where b.trip_id=? and r.status='PENDING'",id)==0&&db.count("select count(*) from fy_trip_booking where trip_id=? and status='REFUNDING'",id)==0,"请先处理本团期退款申请或退款结果");
        db.update("update fy_trip set status='COMPLETED',version=version+1 where id=?",id);
        Map<String,Object> tripRules=TripRules.read(t);
        for(Map<String,Object> b:db.list("select * from fy_trip_booking where trip_id=? and status='PAID' for update",id)){
            db.update("update fy_trip_booking set status='COMPLETED' where id=?",b.get("id"));
            db.update("insert ignore into fy_trip_completed_booking(booking_id,trip_id,member_id) values(?,?,?)",b.get("id"),b.get("trip_id"),b.get("member_id"));
            Map<String,Object> rewardRules=TripRules.referralRulesForBooking(tripRules,b);
            if(b.get("referrer_id")!=null&&TripRules.value(rewardRules,"version",1)>=2){long amount=number(b,"total_cents")*TripRules.value(rewardRules,"referral_bps",0)/10000+TripRules.value(rewardRules,"referral_fixed_cents",0);scheduleReward(number(b,"referrer_id"),number(b,"id"),"REFERRAL",amount,TripRules.value(rewardRules,"referral_delay_hours",0),false);}
            else if(b.get("referrer_id")!=null&&number(t,"referral_coupon_cents")>0){db.update("insert ignore into fy_member_coupon(member_id,source_booking_id,amount_cents,cash_cents,expires_at) values(?,?,?,?,?)",b.get("referrer_id"),b.get("id"),t.get("referral_coupon_cents"),t.get("referral_cash_cents"),now().plusDays(number(t,"coupon_days")));notice(number(b,"referrer_id"),"referral:"+b.get("id"),"REWARD","邀请奖励已到账","好友行程已完成，奖励可在会员卡包查看","pages/member/coupons");}
            notice(number(b,"member_id"),"review:"+b.get("id"),"REVIEW","活动已结束，欢迎评价","请评价行程体验、领队服务和专业度","pages/trip/booking?id="+b.get("id"));
        }audit(actor,"COMPLETE_TRIP",id,"行程完成，结束时间 "+endedAt+"，生成评价提醒和邀请奖励");
    }
    public void review(long member,long booking,Map<String,Object> b){
        member(member);Map<String,Object> order=db.required("select * from fy_trip_booking where id=? and member_id=? for update",booking,member);check("COMPLETED".equals(text(order,"status")),"行程完成后才能评价");
        long experience=ranged(b,"experience_score",1,5),service=ranged(b,"service_score",1,5),skill=ranged(b,"skill_score",1,5);String content=string(b,"content",0,1000);
        Map<String,Object> old=db.one("select * from fy_trip_review where booking_id=?",booking);
        if(old!=null){check(number(old,"experience_score")==experience&&number(old,"service_score")==service&&number(old,"skill_score")==skill&&text(old,"content").equals(content),"该报名已经评价");return;}
        Map<String,Object> t=db.required("select * from fy_trip where id=?",order.get("trip_id"));
        db.update("insert into fy_trip_review(booking_id,trip_id,member_id,leader_id,experience_score,service_score,skill_score,content) values(?,?,?,?,?,?,?,?)",booking,t.get("id"),member,t.get("leader_id"),experience,service,skill,content);
        long reward=number(t,"review_reward_cents");Map<String,Object> rules=TripRules.read(t);scheduleReward(member,booking,"REVIEW",reward,TripRules.value(rules,"review_delay_hours",0),flag(rules,"review_manual"));
    }
    public void moderateReview(long id,boolean visible,boolean deleted,String reason,String actor){check(reason!=null&&reason.length()>=2&&reason.length()<=500,"请填写评价管理原因");db.required("select id from fy_trip_review where id=? for update",id);db.update("update fy_trip_review set visible=?,deleted=? where id=?",visible&&!deleted,deleted,id);audit(actor,"MODERATE_REVIEW",id,reason+"；仅影响公开展示，保留评级及奖励记录");}
    public void credit(long member,String key,long cents,String kind,long business){
        lockMember(member);if(db.count("select count(*) from fy_wallet_ledger where event_key=?",key)>0)return;
        db.update("insert into fy_wallet_ledger(event_key,member_id,delta_cents,kind,business_id) values(?,?,?,?,?)",key,member,cents,kind,business);
        BigDecimal amount=BigDecimal.valueOf(cents,2);db.update("update fy_member set withdrawable=coalesce(withdrawable,0)+?,earnings=coalesce(earnings,0)+? where member_id=?",amount,cents>0?amount:BigDecimal.ZERO,member);
    }
    public Map<String,Object> features(){return map("discover",BusinessAvailability.enabled(db,"discoverEnabled"),"activities",BusinessAvailability.enabled(db,"activitiesEnabled"),"community",BusinessAvailability.enabled(db,"communityEnabled"),"mall",BusinessAvailability.enabled(db,"mallEnabled"),"withdrawal",BusinessAvailability.enabled(db,"withdrawalEnabled"),"membership",db.count("select count(*) from fy_member_plan where enabled=true")>0,"stores",db.count("select count(*) from fy_partner_store where enabled=true")>0);}
    public List<Map<String,Object>> plans(){return db.list("select * from fy_member_plan where enabled=true order by rank_no,price_cents");}
    public Map<String,Object> benefits(long member){member(member);return map("plans",plans(),"purchases",db.list("select p.*,m.name,m.benefits,m.rank_no from fy_member_purchase p join fy_member_plan m on m.id=p.plan_id where p.member_id=? order by p.id desc limit 100",member),"consumption_cents",consumption(member),"effective_plans",effectivePlans(member),"stores",db.list("select * from fy_partner_store where enabled=true order by city,name limit 200"));}
    private long consumption(long member){return db.count("select coalesce(sum(total_cents),0) from fy_trip_booking where member_id=? and status='COMPLETED'",member)+db.count("select coalesce(sum(total_cents),0) from fy_shop_order where member_id=? and order_status='COMPLETED'",member);}
    private List<Map<String,Object>> effectivePlans(long member){return db.list("select p.* from fy_member_plan p where p.enabled=true and ((p.consumption_cents>0 and p.consumption_cents<=?) or exists(select 1 from fy_member_purchase b where b.plan_id=p.id and b.member_id=? and b.status='PAID' and (b.lifetime=true or b.expires_at>now()))) order by p.rank_no desc",consumption(member),member);}
    public String memberLevel(long member){List<Map<String,Object>> active=effectivePlans(member);return active.isEmpty()?"普通会员":text(active.get(0),"name");}
    private int discount(long member,long activity){int best=10000;for(Map<String,Object> p:effectivePlans(member)){String ids=text(p,"activity_ids");if(Arrays.asList(ids.split(",")).contains(String.valueOf(activity)))best=Math.min(best,(int)number(p,"discount_bps"));}return best;}
    public Map<String,Object> purchase(long member,Map<String,Object> b){lockMember(member);long plan=ranged(b,"plan_id",1,Long.MAX_VALUE);String request=string(b,"request_id",8,64);Map<String,Object> old=db.one("select * from fy_member_purchase where member_id=? and request_id=?",member,request);if(old!=null){check(number(old,"plan_id")==plan,"重复提交的会员套餐不一致");return old;}
        Map<String,Object> p=db.required("select * from fy_member_plan where id=? and enabled=true for update",plan);check(number(p,"price_cents")>0,"该等级通过消费升级，不能直接购买");
        check(!flag(p,"lifetime")||db.count("select count(*) from fy_member_purchase where member_id=? and plan_id=? and lifetime=true and status='PAID'",member,plan)==0,"已开通该终身会员，无需重复购买");
        Map<String,Object> pending=db.one("select * from fy_member_purchase where member_id=? and plan_id=? and status='UNPAID' order by id limit 1",member,plan);if(pending!=null)return pending;
        long id=db.insert("insert into fy_member_purchase(member_id,plan_id,request_id,price_cents,valid_days,lifetime) values(?,?,?,?,?,?)",member,plan,request,p.get("price_cents"),p.get("valid_days"),p.get("lifetime"));newPayment(member,"MEMBERSHIP",id,number(p,"price_cents"),now().plusMinutes(30));return db.required("select * from fy_member_purchase where id=?",id);
    }
    public List<Map<String,Object>> coupons(long member){member(member);return db.list("select *,if(status='AVAILABLE' and expires_at<=now(),'EXPIRED',status) display_status from fy_member_coupon where member_id=? order by id desc limit 200",member);}
    public void convertCoupon(long member,long id){lockMember(member);Map<String,Object> c=db.required("select * from fy_member_coupon where id=? and member_id=? for update",id,member);if("CONVERTED".equals(text(c,"status")))return;check("AVAILABLE".equals(text(c,"status"))&&date(c.get("expires_at")).isAfter(now())&&number(c,"cash_cents")>0,"优惠券不能兑换");db.update("update fy_member_coupon set status='CONVERTED' where id=?",id);credit(member,"coupon:"+id,number(c,"cash_cents"),"COUPON",id);}
    public Map<String,Object> invitationStore(long id){return db.required("select id,name,city from fy_partner_store where id=? and enabled=true",id);}
    public void shareVisit(long member,long referrer,long activity,String request){shareVisit(member,referrer,activity);if(member!=referrer)new PromotionInsights(db).click(referrer,member,activity,request);}
    public void shareVisit(long member,long referrer,long activity){member(member);member(referrer);db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'",activity);if(member==referrer)return;
        if(db.update("insert ignore into fy_share_visit(referrer_id,visitor_id,activity_id) values(?,?,?)",referrer,member,activity)>0)db.update("update fy_member set visit_count=coalesce(visit_count,0)+1 where member_id=?",referrer);
    }
    public Map<String,Object> invitation(long member,Long store){
        member(member);Map<String,Object> partner=store==null||store==0?null:db.required("select id,name,city from fy_partner_store where id=? and enabled=true",store);
        return map("referrer_id",member,"store",partner,"path","/pages/discover/index?referrer="+member+(partner==null?"":"&store="+store));
    }
    public void trackInvitation(long member,Map<String,Object> body){
        invitation(member,body.get("store_id")==null?null:number(body,"store_id"));
        check(db.count("select count(*) from fy_share_event where member_id=? and create_time>=?",member,now().minusDays(1))<500,"分享记录过于频繁");
        db.update("insert ignore into fy_share_event(member_id,activity_id,request_id) values(?,0,?)",member,string(body,"request_id",8,64));
    }
    public void invitationVisit(long member,Map<String,Object> body){
        long referrer=ranged(body,"referrer_id",1,Long.MAX_VALUE),store=body.get("store_id")==null?0:ranged(body,"store_id",0,Long.MAX_VALUE);
        member(member);invitation(referrer,store);if(member==referrer)return;
        db.update("insert into fy_invite_visit(referrer_id,visitor_id,store_id) values(?,?,?) on duplicate key update last_visit_at=now()",referrer,member,store);
        new PromotionInsights(db).click(referrer,member,0,string(body,"share_request_id",0,64));
    }
    public Map<String,Object> share(long member,long activity){member(member);db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'",activity);return map("referrer_id",member,"path","/pages/activity/detail?id="+activity+"&referrer="+member);}
    public void trackShare(long member,long activity,Map<String,Object> body){share(member,activity);String request=string(body,"request_id",8,64);check(db.count("select count(*) from fy_share_event where member_id=? and create_time>date_sub(now(),interval 1 day)",member)<500,"分享记录过于频繁");db.update("insert ignore into fy_share_event(member_id,activity_id,request_id) values(?,?,?)",member,activity,request);}
    public Map<String,Object> promotion(long member){member(member);return map("shares",db.count("select count(*) from fy_share_event where member_id=?",member),"visitors",db.count("select count(*) from (select visitor_id from fy_share_visit where referrer_id=? union select visitor_id from fy_invite_visit where referrer_id=?) v",member,member),"bookings",db.count("select count(*) from fy_trip_booking where referrer_id=? and status in ('PAID','COMPLETED')",member),"completed",db.count("select count(*) from fy_trip_booking where referrer_id=? and status='COMPLETED'",member),"coupons",db.count("select count(*) from fy_member_coupon where member_id=?",member),"commission_cents",db.count("select coalesce(sum(amount_cents),0) from fy_reward_task where member_id=? and kind='REFERRAL' and status='SUCCESS'",member),"pending_commission_cents",db.count("select coalesce(sum(amount_cents),0) from fy_reward_task where member_id=? and kind='REFERRAL' and status in ('PENDING','REVIEW')",member));}
    public Map<String,Object> wallet(long member){Map<String,Object> m=member(member);return map("withdrawable",m.get("withdrawable"),"minimum_cents",1,"processing_hours",config("withdrawProcessingHours"),"rewards",db.list("select kind,amount_cents,status,due_at,reason from fy_reward_task where member_id=? order by id desc limit 100",member),"ledger",db.list("select * from fy_wallet_ledger where member_id=? order by id desc limit 200",member),"payouts",payouts(member));}
    public List<Map<String,Object>> payouts(long member){return db.list("select id,bill_no,kind,trip_id,amount_cents,status,reason,package_info,create_time from fy_business_payout where member_id=? order by id desc limit 200",member);}
    public Map<String,Object> requestPayout(long member,Map<String,Object> b){
        return requestPayout(member,b,null);
    }
    public Map<String,Object> requestPayout(long member,Map<String,Object> b,String merchant){
        BusinessAvailability.requireWithdrawal(db);
        String kind=string(b,"kind",1,24),request=string(b,"request_id",8,64);long cents=ranged(b,"amount_cents",1,5000000);Long trip=null;
        if("ADVANCE".equals(kind)){requireLeader(member);trip=ranged(b,"trip_id",1,Long.MAX_VALUE);Map<String,Object> t=db.required("select * from fy_trip where id=? and leader_id=? for update",trip,member);check("FORMED".equals(text(t,"status")),"备用金仅限已成团且未结束团期");
            long used=db.count("select coalesce(sum(amount_cents),0) from fy_business_payout where trip_id=? and kind='ADVANCE' and status not in ('REJECTED','FAILED') and request_id<>?",trip,request);check(used+cents<=number(t,"advance_limit_cents"),"超出本团期备用金额度");
            long received=db.count("select coalesce(sum(total_cents),0) from fy_trip_booking b where trip_id=? and status='PAID' and not exists(select 1 from fy_trip_refund_request r where r.booking_id=b.id and r.status='PENDING')",trip);check(used+cents<=received-received*number(t,"settlement_bps")/10000,"备用金不能超过本团期扣除平台费用后的已付款收入");
        }else check("WITHDRAW".equals(kind),"提现类型不合法");
        lockMember(member);Map<String,Object> old=db.one("select * from fy_business_payout where member_id=? and request_id=?",member,request);if(old!=null){check(number(old,"amount_cents")==cents&&kind.equals(text(old,"kind"))&&Objects.equals(old.get("trip_id"),trip),"重复提现内容不一致");return map("id",old.get("id"));}
        if("WITHDRAW".equals(kind)){BigDecimal amount=BigDecimal.valueOf(cents,2);check(db.update("update fy_member set withdrawable=withdrawable-? where member_id=? and withdrawable>=?",amount,member,amount)==1,"可提现余额不足");}
        long id=db.insert("insert into fy_business_payout(bill_no,member_id,request_id,kind,trip_id,amount_cents,reason) values(?,?,?,?,?,?,?)",no("PO"),member,request,kind,trip,cents,string(b,"reason",0,500));
        if(merchant!=null)db.update("update fy_business_payout set wechat_mchid=? where id=?",merchant,id);
        if("WITHDRAW".equals(kind))db.update("insert into fy_wallet_ledger(event_key,member_id,delta_cents,kind,business_id) values(?,?,?,'WITHDRAW_RESERVE',?)","payout-reserve:"+id,member,-cents,id);
        audit("member:"+member,"REQUEST_PAYOUT",id,kind);return map("id",id);
    }
    public void auditPayout(long id,boolean approved,String reason,String actor){Map<String,Object> p=db.required("select * from fy_business_payout where id=? for update",id);check("PENDING".equals(text(p,"status")),"申请已处理");check(approved||reason!=null&&!reason.trim().isEmpty(),"请填写驳回原因");db.update("update fy_business_payout set status=?,reason=? where id=?",approved?"APPROVED":"REJECTED",reason,id);if(!approved&&"WITHDRAW".equals(text(p,"kind")))returnReserved(p);audit(actor,"PAYOUT_REVIEW",id,approved?"同意向渠道发起转账":"驳回："+reason);}
    private void returnReserved(Map<String,Object> p){lockMember(number(p,"member_id"));String key="payout-return:"+p.get("id");if(db.update("insert ignore into fy_wallet_ledger(event_key,member_id,delta_cents,kind,business_id) values(?,?,?,'PAYOUT_RETURN',?)",key,p.get("member_id"),p.get("amount_cents"),p.get("id"))>0)db.update("update fy_member set withdrawable=withdrawable+? where member_id=?",BigDecimal.valueOf(number(p,"amount_cents"),2),p.get("member_id"));}
    public void payoutResult(String no,String status,String channel,String packageInfo){Map<String,Object> p=db.required("select * from fy_business_payout where bill_no=? for update",no);if(Arrays.asList("SUCCESS","FAILED","REJECTED").contains(text(p,"status")))return;
        check(Arrays.asList("APPROVED","PROCESSING","WAIT_USER_CONFIRM").contains(text(p,"status")),"转账状态异常");
        String mapped="SUCCESS".equals(status)?"SUCCESS":Arrays.asList("FAIL","CANCELLED").contains(status)?"FAILED":"WAIT_USER_CONFIRM".equals(status)?"WAIT_USER_CONFIRM":"PROCESSING";
        db.update("update fy_business_payout set status=?,channel_id=?,package_info=? where id=?",mapped,channel,packageInfo,p.get("id"));if("FAILED".equals(mapped)&&"WITHDRAW".equals(text(p,"kind")))returnReserved(p);
    }
    public Map<String,Object> settle(long trip,String actor){Map<String,Object> t=db.required("select * from fy_trip where id=? for update",trip);Map<String,Object> old=db.one("select * from fy_trip_settlement where trip_id=?",trip);if(old!=null)return old;
        check("COMPLETED".equals(text(t,"status")),"行程结束后才能结算");check(db.count("select count(*) from fy_business_payout where trip_id=? and kind='ADVANCE' and status not in ('SUCCESS','FAILED','REJECTED')",trip)==0,"备用金申请或渠道结果尚未完成，请先处理");
        long gross=db.count("select coalesce(sum(case when status='COMPLETED' then total_cents else refund_fee_cents end),0) from fy_trip_booking where trip_id=? and status in ('COMPLETED','REFUNDED')",trip),platform=gross*number(t,"settlement_bps")/10000,advance=db.count("select coalesce(sum(amount_cents),0) from fy_business_payout where trip_id=? and kind='ADVANCE' and status='SUCCESS'",trip),net=gross-platform-advance;
        check(net>=0,"备用金超过应结算收入，请先核对回收方案");
        db.update("insert into fy_trip_settlement(trip_id,member_id,gross_cents,platform_cents,advance_cents,net_cents) values(?,?,?,?,?,?)",trip,t.get("leader_id"),gross,platform,advance,net);if(net>0)credit(number(t,"leader_id"),"settle:"+trip,net,"SETTLEMENT",trip);audit(actor,"SETTLEMENT",trip,"团期结算入账，已扣实际发放备用金");return db.required("select * from fy_trip_settlement where trip_id=?",trip);
    }
    public List<Map<String,Object>> notices(long member){member(member);return db.list("select id,kind,title,body,page,read_at,create_time from fy_member_notice where member_id=? order by id desc limit 200",member);}
    public void readNotice(long member,long id){member(member);check(db.update("update fy_member_notice set read_at=coalesce(read_at,now()) where id=? and member_id=?",id,member)>0,"通知不存在");}
    // The original schedule stays intact for contracts, bookings and future trip templates.
    static void showActualEnd(Map<String,Object> trip,Object approvedSubmissionTime){
        if(approvedSubmissionTime!=null&&"COMPLETED".equals(text(trip,"status"))){
            trip.put("planned_end_at",trip.get("end_at"));
            trip.put("actual_end_at",approvedSubmissionTime);
            trip.put("end_at",approvedSubmissionTime);
        }
    }
    public Map<String,Object> leaderTrip(long member,long id){
        requireLeader(member);db.required("select id from fy_trip where id=? and leader_id=?",id,member);
        Map<String,Object> t=tripDetails(id,false);
        Map<String,Object> completion=db.one("select * from fy_trip_completion where trip_id=?",id);
        t.put("completion",completion);
        // Only the assigned leader's roster is redacted. Staff and the booking owner use separate queries.
        List<Map<String,Object>> bookings=db.list("select id,mode,contact_name,phone,people,status from fy_trip_booking where trip_id=? and status in ('PAID','COMPLETED') order by id",id);
        for(Map<String,Object> booking:bookings){
            String phone=text(booking,"phone");
            booking.put("phone",phone.matches("1[0-9]{10}")?"*******"+phone.substring(7):"****");
            String name=text(booking,"contact_name");
            booking.put("contact_name",name.isEmpty()?"报名人":name.substring(0,name.offsetByCodePoints(0,1))+"**");
        }
        t.put("bookings",bookings);
        return t;
    }
    public void support(long leader,long trip,Object input){requireLeader(leader);db.required("select id from fy_trip where id=? and leader_id=? and status in ('OPEN','FORMED') for update",trip,leader);db.update("update fy_trip set support_json=?,version=version+1 where id=?",normalizeSupport(input),trip);audit("leader:"+leader,"SUPPORT",trip,"更新保障安排");}
    public void checkAccess(long user,boolean administrator,long trip,String scope){if(!administrator)check(db.count("select count(*) from fy_trip_access where user_id=? and trip_id=? and scope=?",user,trip,scope)>0,"当前账号没有该团期资料权限");}
    public List<Map<String,Object>> assigned(long user,boolean administrator,String scope){return db.list("select t.id,t.start_at,coalesce(c.create_time,t.end_at) end_at,t.status,a.title,l.name leader_name,m.phone leader_phone from fy_trip t join fy_activity a on a.activity_id=t.activity_id join fy_leader l on l.member_id=t.leader_id join fy_member m on m.member_id=l.member_id"
            +TripRules.APPROVED_COMPLETION_JOIN+"where ?=true or exists(select 1 from fy_trip_access x where x.trip_id=t.id and x.user_id=? and x.scope=?) order by t.id desc limit 200",administrator,user,scope);}
    public List<Map<String,Object>> rosterForStaff(long user,boolean administrator,long trip,boolean insurance){checkAccess(user,administrator,trip,insurance?"INSURANCE":"CUSTOMER_SERVICE");List<Map<String,Object>> rows=db.list("select id,contact_name,phone,mode,people,roster_cipher from fy_trip_booking where trip_id=? and status in ('PAID','COMPLETED') order by id",trip);for(Map<String,Object> row:rows){row.put("people_detail",insurance?array(identity.decrypt(text(row,"roster_cipher"))):maskedRoster(text(row,"roster_cipher")));row.remove("roster_cipher");}audit("admin:"+user,insurance?"INSURANCE_ACCESS":"CUSTOMER_ACCESS",trip,"查看已授权团期人员资料");return rows;}
}
