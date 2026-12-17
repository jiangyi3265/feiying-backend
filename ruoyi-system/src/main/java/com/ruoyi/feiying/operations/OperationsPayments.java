package com.ruoyi.feiying.operations;

import static com.ruoyi.feiying.operations.OperationsValues.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OperationsPayments {
    private final LegacySignupPayments legacy;private final OperationsStore db;private final OperationsService business;private final WechatPayMerchants merchants;private final TransactionTemplate tx;
    public OperationsPayments(OperationsStore db,OperationsService business,WechatPayChannel channel,PlatformTransactionManager manager){this.db=db;this.legacy=new LegacySignupPayments(db);this.business=business;this.merchants=new WechatPayMerchants(channel);this.tx=new TransactionTemplate(manager);}
    @javax.annotation.PostConstruct public void configureMerchants(){merchants.configure();}
    private boolean transfersEnabled(){WechatPayChannel channel=merchants.active();return "true".equals(channel.setting("FEIYING_TRANSFER_ENABLED"))&&!channel.setting("FEIYING_TRANSFER_SCENE_ID").trim().isEmpty();}
    public void requireTransfers(){BusinessAvailability.requireWithdrawal(db);check(transfersEnabled(),"微信转账暂未开放，当前不能申请提现或备用金，余额不受影响");}
    public Map<String,Object> status(){return map("payment",merchants.active().enabled(),"withdrawal",BusinessAvailability.enabled(db,"withdrawalEnabled"),"mall",BusinessAvailability.enabled(db,"mallEnabled"),"transfer",BusinessAvailability.enabled(db,"withdrawalEnabled")&&transfersEnabled(),"signature",false,"contractMode","LOCAL_PDF","contractExport",true,"message","渠道开关仅表示已启用，真实可用性仍须完成渠道联调");}
    private String openId(long member,WechatPayChannel channel){return text(db.required("select open_id from fy_member_wechat where app_id=? and member_id=?",channel.appId(),member),"open_id");}
    public Map<String,Object> prepare(long member,String kind,long businessId){
        if("SHOP".equals(kind))BusinessAvailability.requireMall(db);
        business.member(member);check(Arrays.asList("BOOKING","MEMBERSHIP","SHOP","SIGNUP").contains(kind),"支付类型不支持");
        if("BOOKING".equals(kind))business.requireBookingContract(member,businessId);
        merchants.active().ready();String payer=openId(member,merchants.active());
        // Commit an uncertain state BEFORE contacting WeChat. An interrupted request must never release seats locally.
        Map<String,Object> p=tx.execute(s->{Map<String,Object> payment="SIGNUP".equals(kind)?legacy.prepare(member,businessId):db.required("select * from fy_business_payment where member_id=? and kind=? and business_id=? for update",member,kind,businessId);check(!Arrays.asList("PAID","CLOSED").contains(text(payment,"status")),"订单已支付或已关闭，请刷新");check(date(payment.get("expires_at")).isAfter(now()),"订单已过付款时间，请刷新");
            if("UNPAID".equals(text(payment,"status"))){
                if(merchants.hasAdditional())db.update("update fy_business_payment set status='CREATING',wechat_mchid=coalesce(wechat_mchid,?) where id=?",merchants.active().merchant(),payment.get("id"));
                else db.update("update fy_business_payment set status='CREATING' where id=?",payment.get("id"));
            }
            return payment;});
        if("SIGNUP".equals(kind)&&number(p,"amount_cents")==0){tx.execute(s->{business.paid(text(p,"payment_no"),"FREE_"+p.get("id"),0);return null;});return map("completed",true);}
        return tx.execute(s->{if("SIGNUP".equals(kind))legacy.lock(businessId);Map<String,Object> locked=db.required("select * from fy_business_payment where id=? for update",p.get("id"));check(Arrays.asList("CREATING","READY").contains(text(locked,"status")),"订单状态已改变，请刷新");
            WechatPayChannel channel=merchants.forRecord(locked);
            String prepay=text(locked,"prepay_id");if(prepay.isEmpty()){
                Map<String,Object> result=channel.call("POST","/v3/pay/transactions/jsapi",map("appid",channel.appId(),"mchid",channel.merchant(),"description",("BOOKING".equals(kind)||"SIGNUP".equals(kind))?"寰球户外生态活动报名":"SHOP".equals(kind)?"寰球户外生态商城":"寰球户外生态会员权益","out_trade_no",locked.get("payment_no"),"time_expire",date(locked.get("expires_at")).atZone(ZONE).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),"notify_url",channel.setting("FEIYING_PAY_NOTIFY_URL"),"amount",map("total",locked.get("amount_cents"),"currency","CNY"),"payer",map("openid",payer)));
                prepay=string(result,"prepay_id",1,100);db.update("update fy_business_payment set status='READY',prepay_id=? where id=?",prepay,locked.get("id"));
            }return channel.client(prepay);
        });
    }
    public Map<String,Object> refresh(long member,String kind,long id){business.member(member);Map<String,Object> p=db.required("select * from fy_business_payment where member_id=? and kind=? and business_id=?",member,kind,id);if(Arrays.asList("CREATING","READY").contains(text(p,"status")))query(number(p,"id"),false);return db.required("select status,amount_cents,paid_at from fy_business_payment where id=?",p.get("id"));}
    public void cancel(long member,String kind,long id){
        business.member(member);
        if("SIGNUP".equals(kind)&&Boolean.TRUE.equals(tx.execute(s->legacy.cancelUnprepared(member,id))))return;
        Map<String,Object> p=db.required("select id from fy_business_payment where member_id=? and kind=? and business_id=?",member,kind,id);
        query(number(p,"id"),true);
    }
    public void query(long id,boolean close){tx.execute(s->{legacy.lockPayment(id);Map<String,Object> p=db.required("select * from fy_business_payment where id=? for update",id);if(Arrays.asList("PAID","CLOSED").contains(text(p,"status")))return null;
        if("UNPAID".equals(text(p,"status"))){if(close)business.cancelClosedPayment(id);return null;}
        WechatPayChannel channel=merchants.forRecord(p);
        Map<String,Object> r=channel.call("GET","/v3/pay/transactions/out-trade-no/"+text(p,"payment_no")+"?mchid="+channel.merchant(),null);
        if("SUCCESS".equals(text(r,"trade_state"))){check(text(p,"payment_no").equals(text(r,"out_trade_no")),"查单返回的支付订单不匹配");acceptPayment(r,channel);}
        else if(close){if(!flag(r,"not_found")&&!"CLOSED".equals(text(r,"trade_state")))channel.call("POST","/v3/pay/transactions/out-trade-no/"+text(p,"payment_no")+"/close",map("mchid",channel.merchant()));business.cancelClosedPayment(id);}return null;});}
    public void acceptNotification(String merchant,String serial,String timestamp,String nonce,String signature,String raw){
        WechatPayChannel source=merchants.named(merchant);
        source.verify(serial,timestamp,nonce,signature,raw);
        Map<String,Object> result=source.decryptNotification(raw);
        check(source.merchant().equals(text(result,"mchid")),"回调与收款商户不匹配");
        acceptPayment(result);
    }
    public void acceptPayment(Map<String,Object> result){
        WechatPayChannel owner=merchants.active();
        if(merchants.hasAdditional())owner=merchants.forRecord(db.required("select wechat_mchid from fy_business_payment where payment_no=?",string(result,"out_trade_no",1,40)));
        acceptPayment(result,owner);
    }
    private void acceptPayment(Map<String,Object> result,WechatPayChannel channel){check(channel.merchant().equals(text(result,"mchid"))&&channel.appId().equals(text(result,"appid")),"支付商户或小程序不匹配");check("SUCCESS".equals(text(result,"trade_state")),"尚未支付成功");Map<String,Object> amount=object(json(result.get("amount")));check("CNY".equals(text(amount,"currency")),"支付币种不正确");business.paid(string(result,"out_trade_no",1,40),string(result,"transaction_id",1,100),number(amount,"total"));}
    public void refund(long id){tx.execute(s->{Map<String,Object> first=db.required("select payment_id from fy_business_refund where id=?",id);legacy.lockPayment(number(first,"payment_id"));Map<String,Object> r=db.required("select * from fy_business_refund where id=? for update",id);if("SUCCESS".equals(text(r,"status")))return null;Map<String,Object> p=db.required("select * from fy_business_payment where id=?",r.get("payment_id"));
        if(text(p,"transaction_id").startsWith("BAL_")){business.balanceRefund(id);return null;}
        if(number(r,"amount_cents")==0){business.refunded(text(r,"refund_no"),"FREE_"+id,0);return null;}
        WechatPayChannel channel=merchants.forRecord(p);
        Map<String,Object> outcome=channel.call("GET","/v3/refund/domestic/refunds/"+text(r,"refund_no"),null);
        if(flag(outcome,"not_found"))outcome=channel.call("POST","/v3/refund/domestic/refunds",map("out_trade_no",p.get("payment_no"),"out_refund_no",r.get("refund_no"),"reason",r.get("reason"),"amount",map("refund",r.get("amount_cents"),"total",p.get("amount_cents"),"currency","CNY")));
        check(text(r,"refund_no").equals(text(outcome,"out_refund_no"))&&text(p,"payment_no").equals(text(outcome,"out_trade_no")),"退款订单不匹配");Map<String,Object> amount=object(json(outcome.get("amount")));check(number(amount,"refund")==number(r,"amount_cents")&&number(amount,"total")==number(p,"amount_cents"),"退款金额不匹配");
        if("SUCCESS".equals(text(outcome,"status")))business.refunded(text(r,"refund_no"),string(outcome,"refund_id",1,100),number(amount,"refund"));else db.update("update fy_business_refund set status=?,error_message=null,update_time=now() where id=?",text(outcome,"status"),id);return null;});}
    public Map<String,Object> requestPayout(long member,Map<String,Object> input){
        requireTransfers();
        return business.requestPayout(member,input,merchants.hasAdditional()?merchants.active().merchant():null);
    }
    public void transfer(long id){tx.execute(s->{Map<String,Object> p=db.required("select * from fy_business_payout where id=? for update",id);if(!Arrays.asList("APPROVED","PROCESSING","WAIT_USER_CONFIRM").contains(text(p,"status")))return null;
        WechatPayChannel channel=merchants.forRecord(p);
        check("true".equals(channel.setting("FEIYING_TRANSFER_ENABLED")),"商家转账未配置");
        String openid=openId(number(p,"member_id"),channel);Map<String,Object> r=channel.call("GET","/v3/fund-app/mch-transfer/transfer-bills/out-bill-no/"+text(p,"bill_no"),null);
        if(flag(r,"not_found")){String scene=channel.setting("FEIYING_TRANSFER_SCENE_ID");check(!scene.isEmpty(),"请配置已开通的商家转账场景");Map<String,Object> payload=map("appid",channel.appId(),"out_bill_no",p.get("bill_no"),"transfer_scene_id",scene,"openid",openid,"transfer_amount",p.get("amount_cents"),"transfer_remark","ADVANCE".equals(text(p,"kind"))?"团期备用金":"寰球户外生态收益提现","user_recv_perception",channel.setting("FEIYING_TRANSFER_PERCEPTION"),"transfer_scene_report_infos",array(channel.setting("FEIYING_TRANSFER_REPORT_JSON")));
            if(number(p,"amount_cents")>=200000){String name=text(business.member(number(p,"member_id")),"real_name");check(name.length()>=2,"大额转账请先在会员资料中填写与微信实名一致的真实姓名");payload.put("user_name",channel.encryptName(name));}
            r=channel.call("POST","/v3/fund-app/mch-transfer/transfer-bills",payload);}
        check(text(p,"bill_no").equals(text(r,"out_bill_no")),"转账单号不匹配");if(r.containsKey("transfer_amount"))check(number(p,"amount_cents")==number(r,"transfer_amount"),"转账金额不匹配");if(r.containsKey("openid"))check(openid.equals(text(r,"openid")),"转账收款人不匹配");
        business.payoutResult(text(p,"bill_no"),string(r,"state",1,40),string(r,"transfer_bill_no",1,100),text(r,"package_info"));return null;});}
    public Map<String,Object> confirmTransfer(long member,long id){business.member(member);Map<String,Object> p=db.required("select * from fy_business_payout where id=? and member_id=?",id,member);check("WAIT_USER_CONFIRM".equals(text(p,"status")),"当前转账不需要确认");WechatPayChannel channel=merchants.forRecord(p);return map("mchId",channel.merchant(),"appId",channel.appId(),"package",p.get("package_info"));}
}
