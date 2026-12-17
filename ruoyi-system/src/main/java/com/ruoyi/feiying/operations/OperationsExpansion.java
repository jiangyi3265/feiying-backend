package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** End-to-end workflows from the final scope comments. All member IDs come from authenticated controllers. */
@Service @Transactional
public class OperationsExpansion {
    private final OperationsStore db;private final OperationsService service;
    @org.springframework.beans.factory.annotation.Autowired private OperationsRewards rewards;
    public OperationsExpansion(OperationsStore db,OperationsService service){this.db=db;this.service=service;}
    private Map<String,Object> ownTrip(long member,long id){service.requireLeader(member);return db.required("select * from fy_trip where id=? and leader_id=? for update",id,member);}
    public void accept(long member,long trip){Map<String,Object> t=ownTrip(member,trip);check("FORMED".equals(text(t,"status")),"仅已成团行程可确认承接");db.update("update fy_trip set accepted_at=coalesce(accepted_at,now()) where id=?",trip);service.audit("leader:"+member,"ACCEPT_TRIP",trip,"领队已确认接团");}
    public void completion(long member,long trip,Map<String,Object> b){
        Map<String,Object> t=ownTrip(member,trip);
        check("FORMED".equals(text(t,"status")),"仅已成团的行程可提交完成资料");
        LocalDateTime submittedAt=now().withNano(0);
        check(!date(t.get("start_at")).isAfter(submittedAt),"还没到出发时间，请在行程结束后提交");
        String name=string(b,"location_name",2,200),note=string(b,"note",0,1000);
        Double lat=TripRules.coordinate(b,"latitude",90),lng=TripRules.coordinate(b,"longitude",180);check(lat!=null&&lng!=null,"请添加集散地定位");
        List<Map<String,Object>> photos=array(json(b.get("photos")));check(!photos.isEmpty()&&photos.size()<=9,"请上传1至9张行程照片");
        List<Map<String,Object>> safe=new ArrayList<>();for(Map<String,Object> photo:photos){String file=string(photo,"id",1,80);db.required("select id from fy_private_file where id=? and member_id=? and media_type in ('image/jpeg','image/png')",file,member);safe.add(map("id",file));}
        Map<String,Object> old=db.one("select * from fy_trip_completion where trip_id=? for update",trip);check(old==null||"REJECTED".equals(text(old,"status")),"结束申请已提交，请等待审核");
        // Only a successful submission (including a resubmission after rejection) sets the end time.
        if(old==null){
            db.update("insert into fy_trip_completion(trip_id,leader_id,location_name,latitude,longitude,photos_json,note,create_time) values(?,?,?,?,?,?,?,?)",
                trip,member,name,lat,lng,json(safe),note,submittedAt);
        }else{
            db.update("update fy_trip_completion set leader_id=?,location_name=?,latitude=?,longitude=?,photos_json=?,note=?,status='PENDING',reason=null,create_time=?,reviewed_at=null where trip_id=?",
                member,name,lat,lng,json(safe),note,submittedAt,trip);
        }
        service.audit("leader:"+member,"REQUEST_COMPLETION",trip,"提交结束定位与行程照片供审核");
    }
    public void auditCompletion(long id,boolean approve,String reason,String actor){
        Map<String,Object> first=db.required("select trip_id from fy_trip_completion where id=?",id);db.required("select id from fy_trip where id=? for update",first.get("trip_id"));
        Map<String,Object> c=db.required("select * from fy_trip_completion where id=? for update",id);check("PENDING".equals(text(c,"status")),"结束申请已处理");check(approve||reason.length()>=2,"请填写驳回原因");
        db.update("update fy_trip_completion set status=?,reason=?,reviewed_at=now() where id=?",approve?"APPROVED":"REJECTED",reason,id);
        if(approve)service.completeTrip(number(c,"trip_id"),null,actor);
        service.audit(actor,"REVIEW_COMPLETION",id,approve?"审核通过，允许财务结算":reason);
        service.notice(number(c,"leader_id"),"completion:"+id+":"+no(""),"LEADER","行程结束审核结果",approve?"行程结束已通过审核，等待财务结算":reason,"pages/leader/trip?id="+c.get("trip_id"));
    }
    public Map<String,Object> cancelParticipation(long member,long booking,Map<String,Object> body){
        service.member(member);Map<String,Object> first=db.required("select trip_id from fy_trip_booking where id=? and member_id=?",booking,member);
        Map<String,Object> trip=db.required("select * from fy_trip where id=? for update",first.get("trip_id"));
        Map<String,Object> order=db.required("select * from fy_trip_booking where id=? and member_id=? for update",booking,member);
        Map<String,Object> existing=db.one("select * from fy_trip_cancel_request where booking_id=?",booking);if(existing!=null)return existing;
        Map<String,Object> rules=object(text(order,"rules_snapshot"));
        check(flag(rules,"cancel_separate")&&flag(rules,"cancel_enabled"),"本单未开放独立取消，请按原规则联系平台或申请取消退款");
        check("PAID".equals(text(order,"status"))&&Arrays.asList("OPEN","FORMED").contains(text(trip,"status")),"当前报名不能取消");
        java.time.LocalDateTime cancelledAt=now();
        java.time.LocalDateTime departure=TripRules.refundDeparture(rules,trip);
        check(TripRules.calendarRefund(rules)?!cancelledAt.toLocalDate().isAfter(departure.toLocalDate()):!cancelledAt.isAfter(departure.minusHours(TripRules.value(rules,"cancel_before_hours",0))),"已超过本单取消报名截止时间");
        if(TripRules.calendarRefund(rules))check(body.containsKey("expected_fee_cents")&&number(body,"expected_fee_cents")==TripRules.refundFee(rules,number(order,"total_cents"),departure,cancelledAt),"退款金额已变化，请刷新并重新确认取消");
        check(db.count("select count(*) from fy_trip_refund_request where booking_id=? and status in ('PENDING','APPROVED')",booking)==0,"本单已有退款申请，请先核对处理进度");
        check(flag(body,"agreed"),"请确认取消后退出行程，退款需另行申请");String reason=string(body,"reason",2,500);
        db.update("insert into fy_trip_cancel_request(booking_id,member_id,reason,create_time) values(?,?,?,?)",booking,member,reason,cancelledAt);
        db.update("update fy_trip_booking set status='CANCELLED',active_key=null,version=version+1 where id=?",booking);
        service.audit("member:"+member,"CANCEL_PARTICIPATION",booking,"按本单约定退出行程，退款另行申请");
        service.notice(member,"participation-cancel:"+booking,"BOOKING","报名已取消","已退出行程，如需退款请在本单退款截止前另行申请。","pages/trip/booking?id="+booking);
        service.notice(number(trip,"leader_id"),"leader-cancel:"+booking,"LEADER","有参加人取消报名","参加名单已更新，请查看本团期。","pages/leader/trip?id="+trip.get("id"));
        return db.required("select * from fy_trip_cancel_request where booking_id=?",booking);
    }
    public Map<String,Object> requestRefund(long member,long booking,Map<String,Object> body){
        service.member(member);Map<String,Object> initial=db.required("select trip_id from fy_trip_booking where id=? and member_id=?",booking,member);
        Map<String,Object> t=db.required("select * from fy_trip where id=? for update",initial.get("trip_id"));
        Map<String,Object> b=db.required("select * from fy_trip_booking where id=? and member_id=? for update",booking,member);
        Map<String,Object> old=db.one("select * from fy_trip_refund_request where booking_id=? for update",booking);if(old!=null&&!"REJECTED".equals(text(old,"status")))return old;
        Map<String,Object> rules=text(b,"rules_snapshot").isEmpty()?TripRules.read(t):object(text(b,"rules_snapshot"));check(flag(rules,"refund_enabled"),"本团期暂未开放自助退款，请联系平台处理");
        if(flag(rules,"cancel_separate")){
            check("CANCELLED".equals(text(b,"status"))&&db.count("select count(*) from fy_trip_cancel_request where booking_id=?",booking)>0,"请先按本单约定取消报名，再申请退款");
        }else check("PAID".equals(text(b,"status"))&&Arrays.asList("OPEN","FORMED").contains(text(t,"status")),"该报名当前不能申请取消退款");
        if(!TripRules.calendarRefund(rules))check(!now().isAfter(date(t.get("start_at")).minusHours(TripRules.value(rules,"refund_before_hours",0))),"已超过本单约定的退款申请时间，请联系平台");
        check(flag(body,"agreed"),"请确认退款金额和规则");String reason=string(body,"reason",2,500);
        java.time.LocalDateTime cancelledAt=now();
        if(TripRules.calendarRefund(rules))cancelledAt=date(db.required("select create_time from fy_trip_cancel_request where booking_id=?",booking).get("create_time"));
        long fee=TripRules.refundFee(rules,number(b,"total_cents"),TripRules.refundDeparture(rules,t),cancelledAt),amount=number(b,"total_cents")-fee;
        check(amount>0,"按本单规则无可退金额，请联系平台处理");
        db.update("insert into fy_trip_refund_request(booking_id,member_id,amount_cents,fee_cents,reason,due_at) values(?,?,?,?,?,?) on duplicate key update amount_cents=values(amount_cents),fee_cents=values(fee_cents),reason=values(reason),due_at=values(due_at),status='PENDING',review_reason=null,reviewed_at=null,create_time=now()",booking,member,amount,fee,reason,now().plusHours(TripRules.value(rules,"refund_sla_hours",24)));
        service.audit("member:"+member,"REQUEST_REFUND",booking,"客户主动申请取消报名并按订单规则退款");return db.required("select * from fy_trip_refund_request where booking_id=?",booking);
    }
    public void auditRefund(long id,boolean approve,String reason,String actor){
        Map<String,Object> first=db.required("select r.booking_id,b.trip_id from fy_trip_refund_request r join fy_trip_booking b on b.id=r.booking_id where r.id=?",id);
        db.required("select id from fy_trip where id=? for update",first.get("trip_id"));Map<String,Object> b=db.required("select * from fy_trip_booking where id=? for update",first.get("booking_id"));
        Map<String,Object> req=db.required("select * from fy_trip_refund_request where id=? for update",id);check("PENDING".equals(text(req,"status")),"退款申请已处理");check(approve||reason.length()>=2,"请填写驳回原因");
        if(approve){check("PAID".equals(text(b,"status"))||("CANCELLED".equals(text(b,"status"))&&db.count("select count(*) from fy_trip_cancel_request where booking_id=?",b.get("id"))>0),"报名状态已变化，请先核对原退款记录");Map<String,Object> pay=db.required("select * from fy_business_payment where kind='BOOKING' and business_id=? and status='PAID' for update",b.get("id"));
            check(db.count("select count(*) from fy_business_refund where payment_id=?",pay.get("id"))==0,"原支付已有退款任务，请核对");
            db.update("insert into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",no("RF"),pay.get("id"),req.get("amount_cents"),"客户申请取消报名");
            db.update("update fy_trip_booking set status='REFUNDING',refund_fee_cents=?,active_key=null,version=version+1 where id=?",req.get("fee_cents"),b.get("id"));
        }
        db.update("update fy_trip_refund_request set status=?,review_reason=?,reviewed_at=now() where id=?",approve?"APPROVED":"REJECTED",reason,id);
        service.audit(actor,"REVIEW_REFUND",id,approve?"审核通过，已建立原路退款任务":reason);
        service.notice(number(b,"member_id"),"refund-review:"+id+":"+no(""),"REFUND","退款申请审核结果",approve?"已进入原支付渠道退款流程，到账以渠道结果为准":reason,"pages/trip/booking?id="+b.get("id"));
    }
    public void rewardReview(long id,boolean approve,String reason,String actor){
        Map<String,Object> r=db.required("select * from fy_reward_task where id=? for update",id);check("REVIEW".equals(text(r,"status")),"奖励不在待审核状态");check(approve||reason.length()>=2,"请填写审核原因");
        db.update("update fy_reward_task set status=?,reason=? where id=?",approve?"PENDING":"REJECTED",reason,id);service.audit(actor,"REVIEW_REWARD",id,approve?"通过，按约定时间发放":reason);
    }
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void rewardsDue(){rewards.processDue();}
    public List<Map<String,Object>> leaderActivities(long member){service.requireLeader(member);return db.list("select distinct a.activity_id,a.title from fy_activity a where a.del_flag='0' and (exists(select 1 from fy_trip_proposal p where p.activity_id=a.activity_id and p.member_id=? and p.status='APPROVED') or exists(select 1 from fy_trip t where t.activity_id=a.activity_id and t.leader_id=?))",member,member);}
    public Map<String,Object> draft(long member,Map<String,Object> body){
        service.requireLeader(member);long activity=ranged(body,"activity_id",1,Long.MAX_VALUE);check(leaderActivities(member).stream().anyMatch(a->number(a,"activity_id")==activity),"只能为本人负责的路线安排团期");
        java.time.LocalDateTime start=date(body.get("start_at")),end=date(body.get("end_at")),deadline=date(body.get("deadline"));check(deadline.isAfter(now())&&!deadline.isAfter(start)&&end.isAfter(start),"请核对出发、结束和报名截止日期");
        long min=ranged(body,"min_people",1,10000),capacity=ranged(body,"capacity",min,10000);
        Map<String,Object> safe=map("activity_id",activity,"leader_id",member,"start_at",start.toString(),"end_at",end.toString(),"deadline",deadline.toString(),"min_people",min,"capacity",capacity,"drive_cents",ranged(body,"drive_cents",0,100000000),"ride_cents",ranged(body,"ride_cents",0,100000000),"note",string(body,"note",0,1000));
        long id=db.insert("insert into fy_leader_trip_draft(member_id,activity_id,content_json) values(?,?,?)",member,activity,json(safe));return map("id",id);
    }
    public List<Map<String,Object>> drafts(long member){service.requireLeader(member);return db.list("select d.*,a.title from fy_leader_trip_draft d join fy_activity a on a.activity_id=d.activity_id where d.member_id=? order by d.id desc limit 100",member);}
    public Map<String,Object> publishDraft(long id,Map<String,Object> configured,String actor){Map<String,Object> draft=db.required("select * from fy_leader_trip_draft where id=? for update",id);check("PENDING".equals(text(draft,"status")),"团期申请已处理");
        Map<String,Object> b=new LinkedHashMap<>(configured);b.remove("id");b.put("activity_id",draft.get("activity_id"));b.put("leader_id",draft.get("member_id"));
        Map<String,Object> trip=service.saveTrip(b,actor);db.update("update fy_leader_trip_draft set status='APPROVED',trip_id=? where id=?",trip.get("id"),id);service.audit(actor,"PUBLISH_LEADER_TRIP",id,"发布领队规划团期，仍由提交领队负责");return trip;}
    public void rejectDraft(long id,String reason,String actor){check(reason.length()>=2,"请填写原因");check(db.update("update fy_leader_trip_draft set status='REJECTED',reason=? where id=? and status='PENDING'",reason,id)==1,"申请已处理");service.audit(actor,"REJECT_TRIP_DRAFT",id,reason);}
    public List<Map<String,Object>> community(Long parent){return db.list("select p.id,p.parent_id,p.content,p.photos_json,p.create_time,m.nick_name,m.avatar,(select count(*) from fy_community_post c where c.parent_id=p.id and c.status='APPROVED') comments from fy_community_post p join fy_member m on m.member_id=p.member_id where p.status='APPROVED' and m.status='0' and m.del_flag='0' and (p.parent_id is null or exists(select 1 from fy_community_post root where root.id=p.parent_id and root.status='APPROVED')) and ((? is null and p.parent_id is null) or p.parent_id=?) order by p.id desc limit 100",parent,parent);}
    public List<Map<String,Object>> myPosts(long member){service.member(member);return db.list("select id,parent_id,content,photos_json,status,reason,create_time from fy_community_post where member_id=? order by id desc limit 100",member);}
    public List<Map<String,Object>> footprints(long activity){return db.list("select p.id,p.content,p.photos_json,p.create_time,m.nick_name from fy_community_post p join fy_member m on m.member_id=p.member_id join fy_activity a on a.activity_id=p.activity_id where p.activity_id=? and p.status='APPROVED' and p.parent_id is null and a.status='0' and a.del_flag='0' and m.status='0' and m.del_flag='0' order by p.id desc limit 100",activity);}
    public Map<String,Object> post(long member,Map<String,Object> b){service.member(member);String request=string(b,"request_id",8,64);Map<String,Object> old=db.one("select id from fy_community_post where member_id=? and request_id=?",member,request);if(old!=null)return old;
        check(db.count("select count(*) from fy_community_post where member_id=? and create_time>date_sub(now(),interval 1 hour)",member)<20,"发布过于频繁，请稍后再试");
        Long parent=b.get("parent_id")==null?null:ranged(b,"parent_id",1,Long.MAX_VALUE);if(parent!=null)db.required("select id from fy_community_post where id=? and parent_id is null and status='APPROVED'",parent);
        String content=string(b,"content",1,2000);List<Map<String,Object>> photos=array(json(b.getOrDefault("photos",Collections.emptyList())));check(photos.size()<=9,"最多上传9张图片");
        List<Map<String,Object>> safe=new ArrayList<>();for(Map<String,Object> p:photos){String file=string(p,"id",1,80);db.required("select id from fy_private_file where id=? and member_id=? and media_type in ('image/jpeg','image/png')",file,member);safe.add(map("id",file));}
        Long activity=b.get("activity_id")==null?null:ranged(b,"activity_id",1,Long.MAX_VALUE);
        if(activity!=null){check(parent==null,"回复不能变为现场足迹");check(leaderActivities(member).stream().anyMatch(x->number(x,"activity_id")==activity),"仅负责此路线的领队可发布现场足迹");}
        return map("id",db.insert("insert into fy_community_post(member_id,request_id,parent_id,content,photos_json,activity_id) values(?,?,?,?,?,?)",member,request,parent,content,json(safe),activity));}
    public void removePost(long member,long id){service.member(member);check(db.update("update fy_community_post set status='DELETED' where id=? and member_id=?",id,member)==1,"内容不存在或无权操作");db.update("update fy_community_post set status='HIDDEN' where parent_id=?",id);}
    public void moderatePost(long id,String action,String reason,String actor){check(Arrays.asList("approve","reject","hide").contains(action),"操作不支持");Map<String,Object> p=db.required("select * from fy_community_post where id=? for update",id);check(!"DELETED".equals(text(p,"status")),"用户已删除该内容");check("approve".equals(action)||reason.length()>=2,"请填写处理原因");if(p.get("parent_id")!=null&&"approve".equals(action))db.required("select id from fy_community_post where id=? and status='APPROVED'",p.get("parent_id"));
        db.update("update fy_community_post set status=?,reason=? where id=?","approve".equals(action)?"APPROVED":"reject".equals(action)?"REJECTED":"HIDDEN",reason,id);if(!"approve".equals(action))db.update("update fy_community_post set status='HIDDEN' where parent_id=?",id);service.audit(actor,"COMMUNITY_REVIEW",id,action+":"+reason);}
    public Map<String,Object> communityImage(long post,String file){Map<String,Object> p=db.required("select p.photos_json from fy_community_post p join fy_member m on m.member_id=p.member_id where p.id=? and p.status='APPROVED' and m.status='0' and m.del_flag='0' and (p.parent_id is null or exists(select 1 from fy_community_post root where root.id=p.parent_id and root.status='APPROVED'))",post);check(array(text(p,"photos_json")).stream().anyMatch(x->file.equals(text(x,"id"))),"图片不属于该内容");return db.required("select * from fy_private_file where id=? and media_type in ('image/jpeg','image/png')",file);}
}
