package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.math.BigDecimal;
import java.util.Map;

/** Legacy signup bridge. Call mutations inside the payment transaction.
 * Lock order is signup -> payment -> activity, also used by roster/admin edits. */
final class LegacySignupPayments {
    private final OperationsStore db;
    LegacySignupPayments(OperationsStore db) { this.db = db; }

    void lock(long id) { db.required("select signup_id from fy_signup where signup_id=? for update", id); }
    void lockPayment(long id) {
        Map<String,Object> p = db.one("select kind,business_id from fy_business_payment where id=?", id);
        if (p != null && "SIGNUP".equals(text(p,"kind"))) lock(number(p,"business_id"));
    }
    void lockPayment(String paymentNo) {
        Map<String,Object> p = db.one("select kind,business_id from fy_business_payment where payment_no=?", paymentNo);
        if (p != null && "SIGNUP".equals(text(p,"kind"))) lock(number(p,"business_id"));
    }
    Map<String,Object> prepare(long member, long id) {
        Map<String,Object> signup = db.required("select * from fy_signup where signup_id=? and member_id=? and del_flag='0' for update", id, member);
        check("待付款".equals(text(signup,"signup_status")), "该报名已付款或已取消，请刷新详情");
        long cents = cents(signup);
        check(cents >= 0 && cents <= Integer.MAX_VALUE, "报名金额超出微信支付支持范围");
        Map<String,Object> payment = db.one("select * from fy_business_payment where kind='SIGNUP' and business_id=? for update", id);
        if (payment == null) {
            db.required("select activity_id from fy_activity where activity_id=? and status='0' and del_flag='0'", signup.get("activity_id"));
            db.update("insert into fy_business_payment(payment_no,member_id,kind,business_id,amount_cents,expires_at) values(?,?,'SIGNUP',?,?,?)", no("SG"), member, id, cents, now().plusMinutes(30));
            payment = db.required("select * from fy_business_payment where kind='SIGNUP' and business_id=? for update", id);
        }
        check(number(payment,"member_id") == member && number(payment,"amount_cents") == cents, "报名金额或归属已变化，请联系平台核对");
        return payment;
    }
    Map<String,Object> status(long member,long id) {
        Map<String,Object> signup = db.required("select signup_id,signup_status,amount from fy_signup where signup_id=? and member_id=? and del_flag='0'", id, member);
        Map<String,Object> payment = db.one("select status,amount_cents,expires_at,paid_at from fy_business_payment where kind='SIGNUP' and business_id=? and member_id=?", id, member);
        Map<String,Object> request=db.one("select * from fy_signup_refund_request where signup_id=? and member_id=?",id,member);
        Map<String,Object> refund=db.one("select r.status,r.amount_cents from fy_business_refund r join fy_business_payment p on p.id=r.payment_id where p.kind='SIGNUP' and p.business_id=? and p.member_id=?",id,member);
        return map("signupStatus", signup.get("signup_status"), "payment", payment,
            "canEditPeople", "待付款".equals(text(signup,"signup_status")) && payment == null,
            "canCancel", "待付款".equals(text(signup,"signup_status")),
            "refundRequest",request,"canRequestRefund",payment!=null&&"PAID".equals(text(payment,"status"))&&"进行中".equals(text(signup,"signup_status"))&&refund==null&&(request==null||"REJECTED".equals(text(request,"status"))),"refund",refund);
    }
    /** Returns false when an existing payment must go through channel verification. */
    boolean cancelUnprepared(long member,long id) {
        // The same signup lock used by prepare prevents a payment being created after local cancellation.
        Map<String,Object> signup = db.required("select * from fy_signup where signup_id=? and member_id=? and del_flag='0' for update", id, member);
        Map<String,Object> payment = db.one("select * from fy_business_payment where kind='SIGNUP' and business_id=? for update", id);
        if (payment != null) return false;
        if ("已取消".equals(text(signup,"signup_status"))) return true;
        check("待付款".equals(text(signup,"signup_status")), "仅待付款报名可直接取消，请刷新详情");
        cancelSignup(signup,"member-cancel");
        return true;
    }
    boolean received(Map<String,Object> payment) {
        long id = number(payment,"business_id");
        Map<String,Object> signup = db.required("select * from fy_signup where signup_id=? for update", id);
        if (!"0".equals(text(signup,"del_flag")) || !"待付款".equals(text(signup,"signup_status"))) return false;
        check(number(signup,"member_id") == number(payment,"member_id") && cents(signup) == number(payment,"amount_cents"), "报名与支付金额或归属不匹配");
        // Seats were reserved when this legacy signup was submitted. Do not reserve twice.
        db.update("update fy_signup set signup_status='进行中',update_by='wechat-payment',update_time=now() where signup_id=?", id);
        return true;
    }
    void closed(Map<String,Object> payment) {
        Map<String,Object> signup = db.required("select * from fy_signup where signup_id=? for update", payment.get("business_id"));
        if (!"0".equals(text(signup,"del_flag")) || !"待付款".equals(text(signup,"signup_status"))) return;
        cancelSignup(signup,"wechat-payment-close");
    }
    private void cancelSignup(Map<String,Object> signup,String actor) {
        check(db.update("update fy_activity set joined=joined-? where activity_id=? and joined>=?", signup.get("people_num"), signup.get("activity_id"), signup.get("people_num")) == 1, "报名名额数据异常，请联系平台核对");
        db.update("update fy_signup set signup_status='已取消',update_by=?,update_time=now() where signup_id=?", actor, signup.get("signup_id"));
        // Never infer manual intent from a full capacity: the server-owned marker is authoritative.
        db.update("update fy_activity set recruit_status=case when capacity>0 and joined>=capacity then '已结束' when capacity>0 and capacity-joined<=6 then '即将满员' else '招募中' end where activity_id=? and status='0' and del_flag='0' and recruit_closed_manually=0", signup.get("activity_id"));
    }
    void refunded(Map<String,Object> payment) {
        db.update("update fy_signup set signup_status='已退款',update_by='wechat-refund',update_time=now() where signup_id=? and signup_status in ('退款中','已取消')",payment.get("business_id"));
        db.update("insert ignore into fy_member_notice(event_key,member_id,kind,title,body,page) values(?,?,?,?,?,?)","signup-refunded:"+payment.get("id"),payment.get("member_id"),"REFUND","报名费已退回","退款渠道已确认成功，请核对原支付账户到账记录","pages/signup/detail?id="+payment.get("business_id"));
    }
    private long cents(Map<String,Object> signup) {
        Object amount = signup.get("amount");
        check(amount instanceof BigDecimal, "报名金额无效，请联系平台核对");
        try { return ((BigDecimal) amount).movePointRight(2).longValueExact(); }
        catch (ArithmeticException e) { throw new com.ruoyi.common.exception.ServiceException("报名金额精度不正确"); }
    }
}
