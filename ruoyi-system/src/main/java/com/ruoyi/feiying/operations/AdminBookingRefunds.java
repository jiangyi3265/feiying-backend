package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff-authorized full refunds use the existing durable payment refund queue. */
@Service
@Transactional
public class AdminBookingRefunds {
    private final OperationsStore db;
    private final OperationsService business;
    public AdminBookingRefunds(OperationsStore db, OperationsService business) { this.db=db; this.business=business; }
    private static final String BOOKING = "select id,booking_no,trip_id,member_id,contact_name,phone,people,total_cents,status,version from fy_trip_booking where id=?";
    private static final String PAYMENT = "select id,member_id,amount_cents,status,transaction_id from fy_business_payment where kind='BOOKING' and business_id=?";
    private static final String REFUND = "select id,refund_no,amount_cents,status,error_message,create_time,update_time from fy_business_refund where payment_id=?";

    @Transactional(readOnly=true)
    public Map<String,Object> preview(long id) {
        Map<String,Object> b=db.required(BOOKING,id), t=db.required("select id,activity_id,start_at,end_at,status from fy_trip where id=?",b.get("trip_id"));
        Map<String,Object> p=db.one(PAYMENT,id), r=p==null?null:db.one(REFUND,p.get("id"));
        Map<String,Object> request=db.one("select status from fy_trip_refund_request where booking_id=?",id);
        boolean settled=db.count("select count(*) from fy_trip_settlement where trip_id=?",t.get("id"))>0;
        String blocked=blocked(b,t,p,r,request,settled);
        if(blocked.isEmpty()&&hasCompletedRecords(id))blocked="这笔订单已有行程完成或奖励记录，请先联系财务核对";
        Map<String,Object> result=map("booking_id",id,"booking_no",b.get("booking_no"),"version",b.get("version"),
            "title",db.required("select title from fy_activity where activity_id=?",t.get("activity_id")).get("title"),
            "start_at",t.get("start_at"),"contact_name",b.get("contact_name"),"phone",b.get("phone"),"people",b.get("people"),
            "booking_status",b.get("status"),"paid_cents",p!=null&&"PAID".equals(text(p,"status"))?p.get("amount_cents"):0L,
            "refund_cents",p==null?0L:p.get("amount_cents"),"fee_cents",0L,
            "refund_destination",p!=null&&text(p,"transaction_id").startsWith("BAL_")?"原收益钱包余额":"原微信付款账户",
            "can_refund",blocked.isEmpty(),"blocked_reason",blocked,"refund",r);
        return result;
    }

    private String blocked(Map<String,Object> b,Map<String,Object> t,Map<String,Object> p,Map<String,Object> r,Map<String,Object> request,boolean settled) {
        if(r!=null)return "SUCCESS".equals(text(r,"status"))?"这笔订单已经退款，请查看退款结果。":"这笔订单已有退款记录，请核对原退款进度，不能重复发起。";
        if(settled)return "这期活动已经结算，请先联系财务核对，不能在这里直接退款。";
        if(!Arrays.asList("OPEN","FORMED").contains(text(t,"status"))||"COMPLETED".equals(text(b,"status")))return "行程已经结束或关闭，请先核对结算与奖励，不能在这里直接退款。";
        if(!Arrays.asList("PAID","CANCELLED").contains(text(b,"status")))return "这笔报名不是可退款的已付款订单。";
        if(p==null||!"PAID".equals(text(p,"status"))||text(p,"transaction_id").isEmpty())return "尚未核实付款成功，不能发起退款。";
        if(number(p,"amount_cents")<=0||number(p,"amount_cents")!=number(b,"total_cents")||number(p,"member_id")!=number(b,"member_id"))return "订单与付款信息不一致，请先核对。";
        if(request!=null&&!Arrays.asList("PENDING","REJECTED").contains(text(request,"status")))return "原退款申请已处理，请先核对退款记录。";
        return "";
    }

    public Map<String,Object> refund(long id,Map<String,Object> body,String actor) {
        check(Boolean.TRUE.equals(body.get("confirmed")),"请核对订单并确认全额原路退款");
        String reason=string(body,"reason",2,80).trim();check(reason.length()>=2,"请填写至少2个字的退款原因");
        String expectedNo=string(body,"booking_no",1,40);
        long expectedAmount=ranged(body,"expected_amount_cents",1,1000000000), expectedVersion=ranged(body,"expected_version",0,Integer.MAX_VALUE);
        Map<String,Object> first=db.required("select trip_id from fy_trip_booking where id=?",id);
        // Same trip -> booking lock order as customer cancellation, approval and settlement.
        Map<String,Object> t=db.required("select id,activity_id,start_at,end_at,status from fy_trip where id=? for update",first.get("trip_id"));
        Map<String,Object> b=db.required(BOOKING+" for update",id);
        check(number(b,"trip_id")==number(t,"id")&&expectedNo.equals(text(b,"booking_no")),"订单已变化，请关闭后重新核对");
        Map<String,Object> p=db.one(PAYMENT+" for update",id);
        check(p!=null&&number(p,"amount_cents")==expectedAmount&&number(b,"total_cents")==expectedAmount,"退款金额已变化，请重新核对");
        Map<String,Object> r=db.one(REFUND,p.get("id"));
        // A replay always returns the original refund; never creates a second channel request.
        if(r!=null){Map<String,Object> result=preview(id);result.put("already_requested",true);return result;}
        Map<String,Object> request=db.one("select id,status from fy_trip_refund_request where booking_id=? for update",id);
        String blocked=blocked(b,t,p,null,request,db.count("select count(*) from fy_trip_settlement where trip_id=?",t.get("id"))>0);
        check(blocked.isEmpty(),blocked);
        check(number(b,"version")==expectedVersion,"订单已变化，请关闭后重新核对");
        check(!hasCompletedRecords(id),"这笔订单已有行程完成或奖励记录，请先联系财务核对");
        String review="管理员全额原路退款："+reason;
        if(db.one("select id from fy_trip_cancel_request where booking_id=?",id)==null)
            db.update("insert into fy_trip_cancel_request(booking_id,member_id,reason) values(?,?,?)",id,b.get("member_id"),review);
        if(request==null)db.update("insert into fy_trip_refund_request(booking_id,member_id,amount_cents,fee_cents,reason,status,review_reason,due_at,reviewed_at) values(?,?,?,0,?,'APPROVED',?,?,?)",id,b.get("member_id"),expectedAmount,review,review,now().plusHours(24),now());
        else db.update("update fy_trip_refund_request set amount_cents=?,fee_cents=0,status='APPROVED',review_reason=?,reviewed_at=? where id=?",expectedAmount,review,now(),request.get("id"));
        String refundNo=no("RF");
        db.update("insert into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",refundNo,p.get("id"),expectedAmount,reason);
        check(db.update("update fy_trip_booking set status='REFUNDING',refund_fee_cents=0,active_key=null,version=version+1 where id=? and version=?",id,expectedVersion)==1,"订单已变化，请重新核对");
        business.audit(actor,"ADMIN_FULL_REFUND",id,"报名单="+expectedNo+"，退款="+expectedAmount+"分，退款单="+refundNo+"，原因="+reason);
        Map<String,Object> result=preview(id);result.put("already_requested",false);return result;
    }
    private boolean hasCompletedRecords(long id){return db.count("select count(*) from fy_trip_completed_booking where booking_id=?",id)>0||db.count("select count(*) from fy_reward_task where booking_id=?",id)>0;}
}
