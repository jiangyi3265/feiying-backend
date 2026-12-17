package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.util.Map;

/** Called inside OperationsService transactions. Lock signup before payment and request. */
final class LegacySignupRefunds {
    private final OperationsStore db;
    LegacySignupRefunds(OperationsStore db) { this.db=db; }

    Map<String,Object> request(long member,long signupId,Map<String,Object> body) {
        check(flag(body,"agreed"),"请确认审核通过后取消报名并原路退款");
        String reason=string(body,"reason",2,500);
        Map<String,Object> signup=db.required("select * from fy_signup where signup_id=? and member_id=? and del_flag='0' for update",signupId,member);
        Map<String,Object> payment=db.required("select * from fy_business_payment where kind='SIGNUP' and business_id=? and member_id=? for update",signupId,member);
        Map<String,Object> old=db.one("select * from fy_signup_refund_request where signup_id=? for update",signupId);
        if(old!=null&&!"REJECTED".equals(text(old,"status")))return old;
        check("PAID".equals(text(payment,"status"))&&"进行中".equals(text(signup,"signup_status")),"仅已付款且未完成的报名可申请取消退款");
        check(db.count("select count(*) from fy_business_refund where payment_id=?",payment.get("id"))==0,"已有原路退款记录，请查看退款进度");
        // Old signups have no agreed fee snapshot. Do not invent retroactive fees.
        long cents=number(payment,"amount_cents");
        if(old==null)db.update("insert into fy_signup_refund_request(signup_id,member_id,payment_id,amount_cents,reason) values(?,?,?,?,?)",signupId,member,payment.get("id"),cents,reason);
        else db.update("update fy_signup_refund_request set status='PENDING',reason=?,review_reason=null,reviewed_at=null,create_time=now() where id=?",reason,old.get("id"));
        return db.required("select * from fy_signup_refund_request where signup_id=?",signupId);
    }

    void review(long id,boolean approve,String reason,String actor) {
        Map<String,Object> first=db.required("select signup_id from fy_signup_refund_request where id=?",id);
        Map<String,Object> signup=db.required("select * from fy_signup where signup_id=? for update",first.get("signup_id"));
        Map<String,Object> payment=db.required("select * from fy_business_payment where kind='SIGNUP' and business_id=? for update",signup.get("signup_id"));
        Map<String,Object> request=db.required("select * from fy_signup_refund_request where id=? for update",id);
        String target=approve?"APPROVED":"REJECTED";
        if(target.equals(text(request,"status")))return;
        check("PENDING".equals(text(request,"status")),"退款申请已处理，请刷新后核对");
        check(approve||reason.trim().length()>=2,"请填写驳回原因");
        if(approve) {
            check("PAID".equals(text(payment,"status"))&&"进行中".equals(text(signup,"signup_status")),"报名状态已变化，请核对后处理");
            check(number(request,"payment_id")==number(payment,"id")&&number(request,"member_id")==number(payment,"member_id")&&number(request,"amount_cents")==number(payment,"amount_cents"),"退款金额或付款归属不一致");
            check(db.count("select count(*) from fy_business_refund where payment_id=?",payment.get("id"))==0,"已有退款任务，请先核对");
            check(db.update("update fy_activity set joined=joined-? where activity_id=? and joined>=?",signup.get("people_num"),signup.get("activity_id"),signup.get("people_num"))==1,"报名名额数据异常，请先核对");
            db.update("update fy_signup set signup_status='退款中',update_by=?,update_time=now() where signup_id=?",actor,signup.get("signup_id"));
            db.update("update fy_activity set recruit_status=case when capacity>0 and joined>=capacity then '已结束' when capacity>0 and capacity-joined<=6 then '即将满员' else '招募中' end where activity_id=? and status='0' and del_flag='0' and recruit_closed_manually=0",signup.get("activity_id"));
            db.insert("insert into fy_business_refund(refund_no,payment_id,amount_cents,reason) values(?,?,?,?)",no("RF"),payment.get("id"),request.get("amount_cents"),"活动报名取消退款");
        }
        db.update("update fy_signup_refund_request set status=?,review_reason=?,reviewed_at=now() where id=?",target,reason,id);
        db.update("insert into fy_operations_audit(actor,action,business_id,detail) values(?,?,?,?)",actor,"REVIEW_SIGNUP_REFUND",id,approve?"通过，已取消报名并排队原路全额退款":reason);
        String message=approve?"报名已取消，正在原路退款，到账以支付渠道结果为准":"退款申请未通过："+reason;
        db.update("insert ignore into fy_member_notice(event_key,member_id,kind,title,body,page) values(?,?,?,?,?,?)","signup-refund:"+id+":"+no(""),signup.get("member_id"),"REFUND","报名退款审核结果",message.substring(0,Math.min(message.length(),500)),"pages/signup/detail?id="+signup.get("signup_id"));
    }
}
